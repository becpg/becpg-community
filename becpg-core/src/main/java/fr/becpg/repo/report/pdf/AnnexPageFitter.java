package fr.becpg.repo.report.pdf;

import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.pdfbox.multipdf.LayerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationPopup;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.util.Matrix;

/**
 * Re-imposes the pages of an external annex document on A4 pages, scaled down into the area left
 * free by the running header, the component heading and the footer the aggregator stamps afterwards.
 *
 * Stateless, safe for concurrent use.
 */
final class AnnexPageFitter {

    private static final Log logger = LogFactory.getLog(AnnexPageFitter.class);

    /** Height reserved at the top of a page that receives the running header. */
    static final float HEADER_HEIGHT = 70f;

    /** Height reserved at the top of a page that also receives a component heading. */
    static final float COMPONENT_HEADING_HEIGHT = 95f;

    /** Height reserved at the bottom of a page that receives the pagination footer. */
    static final float FOOTER_HEIGHT = 55f;

    private AnnexPageFitter() {
    }

    /**
     * Builds a copy of a document whose pages leave the reserved bands empty.
     *
     * Each page keeps its orientation and its aspect ratio, is never enlarged and is centred
     * horizontally. What the annotations show (form fields, signatures, stamps, notes) is drawn
     * into the page first, since only the page content is carried over; links are dropped. The
     * source document is modified by that step.
     *
     * @param source the annex document, which must stay open as long as the result is used
     * @param topReserve the height to leave free at the top of each page, in points
     * @param bottomReserve the height to leave free at the bottom of each page, in points
     * @return a new document with one A4 page per source page
     * @throws IOException if a page cannot be imported
     */
    static PDDocument fit(PDDocument source, float topReserve, float bottomReserve) throws IOException {
        refreshFormAppearances(source);
        PDDocument target = new PDDocument();
        try {
            LayerUtility layerUtility = new LayerUtility(target);
            for (PDPage sourcePage : source.getPages()) {
                drawAnnotations(source, sourcePage);
                fitPage(target, layerUtility, source, sourcePage, topReserve, bottomReserve);
            }
            return target;
        } catch (IOException | RuntimeException e) {
            target.close();
            throw e;
        }
    }

    /**
     * Generates the appearance of the form fields a viewer is expected to render itself, so that
     * their value can be drawn into the page.
     *
     * @param source the annex document
     */
    private static void refreshFormAppearances(PDDocument source) {
        PDAcroForm form = source.getDocumentCatalog().getAcroForm();
        if (form == null || !form.getNeedAppearances()) {
            return;
        }
        try {
            form.refreshAppearances();
        } catch (IOException | RuntimeException e) {
            logger.warn("Could not refresh the form fields of an annex document, their value may not be shown: " + e.getMessage());
        }
    }

    /**
     * Draws the visible annotations of a page into its content, then removes them from the page.
     *
     * @param source the annex document
     * @param page the page whose annotations are drawn
     */
    private static void drawAnnotations(PDDocument source, PDPage page) {
        try {
            List<PDAnnotation> annotations = page.getAnnotations();
            if (annotations.isEmpty()) {
                return;
            }
            try (PDPageContentStream canvas = new PDPageContentStream(source, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                for (PDAnnotation annotation : annotations) {
                    drawAnnotation(canvas, annotation);
                }
            }
            page.setAnnotations(new ArrayList<>());
        } catch (IOException | RuntimeException e) {
            logger.warn("Could not draw the annotations of an annex page, they will not be shown: " + e.getMessage());
        }
    }

    /**
     * Draws the normal appearance of an annotation in its rectangle, as a viewer does.
     *
     * @param canvas the content stream of the page holding the annotation
     * @param annotation the annotation to draw
     * @throws IOException if the appearance cannot be written
     */
    private static void drawAnnotation(PDPageContentStream canvas, PDAnnotation annotation) throws IOException {
        if (annotation instanceof PDAnnotationLink || annotation instanceof PDAnnotationPopup || annotation.isHidden() || annotation.isNoView()
                || annotation.isInvisible()) {
            return;
        }
        PDAppearanceStream appearance = annotation.getNormalAppearanceStream();
        PDRectangle rectangle = annotation.getRectangle();
        if (appearance == null || appearance.getBBox() == null || rectangle == null) {
            return;
        }
        Rectangle2D transformedBox = appearance.getBBox().transform(appearance.getMatrix()).getBounds2D();
        if (transformedBox.getWidth() <= 0 || transformedBox.getHeight() <= 0) {
            return;
        }
        AffineTransform placement = new AffineTransform();
        placement.translate(rectangle.getLowerLeftX(), rectangle.getLowerLeftY());
        placement.scale(rectangle.getWidth() / transformedBox.getWidth(), rectangle.getHeight() / transformedBox.getHeight());
        placement.translate(-transformedBox.getX(), -transformedBox.getY());

        canvas.saveGraphicsState();
        canvas.transform(new Matrix(placement));
        canvas.drawForm(appearance);
        canvas.restoreGraphicsState();
    }

    /**
     * Adds to the target document an A4 page showing one source page inside the free area.
     *
     * @param target the document being built
     * @param layerUtility the importer bound to the target document
     * @param source the annex document
     * @param sourcePage the page to re-impose
     * @param topReserve the height to leave free at the top, in points
     * @param bottomReserve the height to leave free at the bottom, in points
     * @throws IOException if the page cannot be imported
     */
    private static void fitPage(PDDocument target, LayerUtility layerUtility, PDDocument source, PDPage sourcePage, float topReserve,
            float bottomReserve) throws IOException {
        PDRectangle cropBox = sourcePage.getCropBox();
        int rotation = Math.floorMod(sourcePage.getRotation(), 360);
        boolean quarterTurn = rotation == 90 || rotation == 270;
        float visibleWidth = quarterTurn ? cropBox.getHeight() : cropBox.getWidth();
        float visibleHeight = quarterTurn ? cropBox.getWidth() : cropBox.getHeight();

        PDRectangle targetBox = visibleWidth > visibleHeight ? new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth())
                : PDRectangle.A4;
        PDPage targetPage = new PDPage(targetBox);
        target.addPage(targetPage);
        if (visibleWidth <= 0 || visibleHeight <= 0) {
            return;
        }

        float availableHeight = targetBox.getHeight() - topReserve - bottomReserve;
        float scale = Math.min(1f, Math.min(targetBox.getWidth() / visibleWidth, availableHeight / visibleHeight));
        float offsetX = (targetBox.getWidth() - visibleWidth * scale) / 2;
        float offsetY = bottomReserve + (availableHeight - visibleHeight * scale) / 2;

        PDFormXObject form = layerUtility.importPageAsForm(source, sourcePage);
        form.setMatrix(new AffineTransform());
        form.setBBox(cropBox);

        AffineTransform placement = new AffineTransform();
        placement.translate(offsetX, offsetY);
        placement.scale(scale, scale);
        placement.concatenate(uprightTransform(rotation, cropBox));
        placement.translate(-cropBox.getLowerLeftX(), -cropBox.getLowerLeftY());

        try (PDPageContentStream canvas = new PDPageContentStream(target, targetPage)) {
            canvas.transform(new Matrix(placement));
            canvas.drawForm(form);
        }
    }

    /**
     * Maps the page content, once moved to the origin, to the way a viewer shows it: a page
     * rotation is a clockwise turn applied at display time.
     *
     * @param rotation the page rotation, a multiple of 90 between 0 and 270
     * @param cropBox the visible box of the page
     * @return the transform that turns the content upright
     */
    private static AffineTransform uprightTransform(int rotation, PDRectangle cropBox) {
        float width = cropBox.getWidth();
        float height = cropBox.getHeight();
        return switch (rotation) {
            case 90 -> new AffineTransform(0, -1, 1, 0, 0, width);
            case 180 -> new AffineTransform(-1, 0, 0, -1, width, height);
            case 270 -> new AffineTransform(0, 1, -1, 0, height, 0);
            default -> new AffineTransform();
        };
    }
}
