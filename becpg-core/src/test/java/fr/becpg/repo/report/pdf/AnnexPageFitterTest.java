package fr.becpg.repo.report.pdf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationRubberStamp;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream;
import org.junit.Test;

import fr.becpg.repo.report.pdf.PdfTestSupport.Word;

/**
 * Tests that annex pages are re-imposed inside the area left free by the header and the footer.
 */
public class AnnexPageFitterTest {

    private static final float TOP = AnnexPageFitter.COMPONENT_HEADING_HEIGHT;
    private static final float BOTTOM = AnnexPageFitter.FOOTER_HEIGHT;
    private static final float DELTA = 0.5f;

    @Test
    public void a4PageWithoutMarginIsScaledBelowTheHeader() throws IOException {
        try (PDDocument source = PdfTestSupport.edgeToEdgeDocument(PDRectangle.A4, 0); PDDocument fitted = fitAndReload(source)) {
            assertPageSize(fitted, PDRectangle.A4.getWidth(), PDRectangle.A4.getHeight());
            assertContentInsideArea(fitted);
            float scale = (PDRectangle.A4.getHeight() - TOP - BOTTOM) / PDRectangle.A4.getHeight();
            assertEquals((PDRectangle.A4.getWidth() - PDRectangle.A4.getWidth() * scale) / 2 + 20 * scale,
                    PdfTestSupport.word(fitted, 0, PdfTestSupport.TOP_TEXT).x(), DELTA);
        }
    }

    @Test
    public void letterLandscapePageKeepsItsOrientation() throws IOException {
        PDRectangle letterLandscape = new PDRectangle(PDRectangle.LETTER.getHeight(), PDRectangle.LETTER.getWidth());
        try (PDDocument source = PdfTestSupport.edgeToEdgeDocument(letterLandscape, 0); PDDocument fitted = fitAndReload(source)) {
            assertPageSize(fitted, PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
            assertContentInsideArea(fitted);
        }
    }

    @Test
    public void rotatedPageIsShownAsAViewerShowsIt() throws IOException {
        float width = PDRectangle.A4.getWidth();
        float height = PDRectangle.A4.getHeight();
        float x = 20;
        float y = height - 12;
        assertRotatedOrigin(90, height, width, y, width - x);
        assertRotatedOrigin(180, width, height, width - x, height - y);
        assertRotatedOrigin(270, height, width, height - y, x);
    }

    private static void assertRotatedOrigin(int rotation, float visibleWidth, float visibleHeight, float shownX, float shownY) throws IOException {
        try (PDDocument source = PdfTestSupport.edgeToEdgeDocument(PDRectangle.A4, rotation); PDDocument fitted = fitAndReload(source)) {
            PDPage page = fitted.getPage(0);
            PDRectangle mediaBox = page.getMediaBox();
            assertEquals("rotation " + rotation, 0, page.getRotation());
            assertEquals("rotation " + rotation, visibleWidth > visibleHeight, mediaBox.getWidth() > mediaBox.getHeight());

            float availableHeight = mediaBox.getHeight() - TOP - BOTTOM;
            float scale = Math.min(1f, Math.min(mediaBox.getWidth() / visibleWidth, availableHeight / visibleHeight));
            float offsetX = (mediaBox.getWidth() - visibleWidth * scale) / 2;
            float offsetY = BOTTOM + (availableHeight - visibleHeight * scale) / 2;

            Word top = PdfTestSupport.words(fitted, 0).get(0);
            assertEquals("rotation " + rotation, PdfTestSupport.TOP_TEXT.substring(0, top.text().length()), top.text());
            assertEquals("rotation " + rotation, offsetX + shownX * scale, top.originX(), DELTA);
            assertEquals("rotation " + rotation, offsetY + shownY * scale, top.originY(), DELTA);
            assertTrue("rotation " + rotation, top.originY() >= BOTTOM - DELTA && top.originY() <= mediaBox.getHeight() - TOP + DELTA);
        }
    }

    @Test
    public void cropBoxNotAtTheOriginIsBroughtBackInsideThePage() throws IOException {
        PDRectangle box = new PDRectangle(50, 80, 400, 500);
        try (PDDocument source = PdfTestSupport.edgeToEdgeDocument(box, 0)) {
            source.getPage(0).setMediaBox(new PDRectangle(0, 0, 600, 800));
            source.getPage(0).setCropBox(box);
            try (PDDocument fitted = fitAndReload(source)) {
                assertPageSize(fitted, PDRectangle.A4.getWidth(), PDRectangle.A4.getHeight());
                assertContentInsideArea(fitted);
                float scale = (PDRectangle.A4.getHeight() - TOP - BOTTOM) / box.getHeight();
                scale = Math.min(1f, Math.min(scale, PDRectangle.A4.getWidth() / box.getWidth()));
                assertEquals((PDRectangle.A4.getWidth() - box.getWidth() * scale) / 2 + 20 * scale,
                        PdfTestSupport.word(fitted, 0, PdfTestSupport.TOP_TEXT).x(), DELTA);
            }
        }
    }

    @Test
    public void smallPageIsNotEnlarged() throws IOException {
        PDRectangle small = new PDRectangle(200, 300);
        try (PDDocument source = PdfTestSupport.edgeToEdgeDocument(small, 0); PDDocument fitted = fitAndReload(source)) {
            Word top = PdfTestSupport.word(fitted, 0, PdfTestSupport.TOP_TEXT);
            Word bottom = PdfTestSupport.word(fitted, 0, PdfTestSupport.BOTTOM_TEXT);
            assertEquals(small.getHeight() - 16, bottom.yFromTop() - top.yFromTop(), DELTA);
            assertContentInsideArea(fitted);
        }
    }

    @Test
    public void everyPageOfTheDocumentIsFitted() throws IOException {
        try (PDDocument source = PdfTestSupport.edgeToEdgeDocument(PDRectangle.A4, 0)) {
            source.addPage(new PDPage(PDRectangle.LETTER));
            try (PDDocument fitted = fitAndReload(source)) {
                assertEquals(2, fitted.getNumberOfPages());
            }
        }
    }

    @Test
    public void stampAnnotationIsDrawnIntoThePage() throws IOException {
        try (PDDocument source = PdfTestSupport.edgeToEdgeDocument(PDRectangle.A4, 0)) {
            PDAppearanceStream appearance = new PDAppearanceStream(source);
            appearance.setBBox(new PDRectangle(100, 20));
            appearance.setResources(new PDResources());
            try (PDPageContentStream canvas = new PDPageContentStream(source, appearance)) {
                PdfTestSupport.showText(canvas, "APPROVED", 2, 5);
            }
            PDAppearanceDictionary appearances = new PDAppearanceDictionary();
            appearances.setNormalAppearance(appearance);
            PDAnnotationRubberStamp stamp = new PDAnnotationRubberStamp();
            stamp.setRectangle(new PDRectangle(200, 400, 100, 20));
            stamp.setAppearance(appearances);
            source.getPage(0).getAnnotations().add(stamp);

            try (PDDocument fitted = fitAndReload(source)) {
                Word approved = PdfTestSupport.word(fitted, 0, "APPROVED");
                float scale = (PDRectangle.A4.getHeight() - TOP - BOTTOM) / PDRectangle.A4.getHeight();
                float offsetX = (PDRectangle.A4.getWidth() - PDRectangle.A4.getWidth() * scale) / 2;
                assertEquals(offsetX + 202 * scale, approved.x(), DELTA);
                assertTrue(fitted.getPage(0).getAnnotations().isEmpty());
            }
        }
    }

    private static PDDocument fitAndReload(PDDocument source) throws IOException {
        try (PDDocument fitted = AnnexPageFitter.fit(source, TOP, BOTTOM)) {
            return Loader.loadPDF(PdfTestSupport.toBytes(fitted));
        }
    }

    private static void assertPageSize(PDDocument document, float width, float height) {
        PDRectangle mediaBox = document.getPage(0).getMediaBox();
        assertEquals(width, mediaBox.getWidth(), DELTA);
        assertEquals(height, mediaBox.getHeight(), DELTA);
    }

    private static void assertContentInsideArea(PDDocument document) throws IOException {
        float pageHeight = document.getPage(0).getMediaBox().getHeight();
        Word top = PdfTestSupport.word(document, 0, PdfTestSupport.TOP_TEXT);
        Word bottom = PdfTestSupport.word(document, 0, PdfTestSupport.BOTTOM_TEXT);
        assertTrue("top word at " + top.yFromTop(), top.yFromTop() >= TOP);
        assertTrue("bottom word at " + bottom.yFromTop(), bottom.yFromTop() <= pageHeight - BOTTOM);
        assertEquals(0f, top.direction(), 0f);
    }
}
