package fr.becpg.repo.report.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.contentstream.operator.OperatorName;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSFloat;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSString;
import org.apache.pdfbox.pdfwriter.ContentStreamWriter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDStream;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.state.PDTextState;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.pdfbox.util.Matrix;
import org.apache.pdfbox.util.Vector;

/**
 * Removes the glyphs drawn inside given regions from the content of a page, so that the text is
 * gone from the page itself and not only hidden under a mask: it no longer comes out in a search
 * or a copy.
 *
 * The glyphs removed are replaced by an equal advance, which leaves the text that follows them in
 * the same operator where it was. A form XObject is removed from the page when all its text lies in the
 * regions, and kept whole otherwise; text drawn by the quote operators is left untouched.
 *
 * Not thread-safe: use one instance per document.
 */
final class PdfTextEraser extends PDFTextStripper {

    /**
     * A text line segment, in the coordinates of the text stripper: horizontal bounds and the
     * baseline distance from the top of the page.
     *
     * @param minX the left bound
     * @param maxX the right bound
     * @param yFromTop the baseline, measured from the top of the page
     * @param yTolerance the accepted distance to the baseline
     */
    record Region(float minX, float maxX, float yFromTop, float yTolerance) {

        private static final float X_TOLERANCE = 0.5f;

        boolean contains(TextPosition position) {
            float centerX = position.getXDirAdj() + position.getWidthDirAdj() / 2;
            return centerX >= minX - X_TOLERANCE && centerX <= maxX + X_TOLERANCE && Math.abs(position.getYDirAdj() - yFromTop) <= yTolerance;
        }
    }

    private static final class ShownString {
        private final byte[] bytes;
        private final PDFont font;
        private final float fontSize;
        private final float horizontalScaling;
        private final List<Matrix> glyphStarts = new ArrayList<>();
        private final List<Boolean> erased = new ArrayList<>();
        private Matrix end;

        private ShownString(byte[] bytes, PDTextState textState) {
            this.bytes = bytes;
            this.font = textState.getFont();
            this.fontSize = textState.getFontSize();
            this.horizontalScaling = textState.getHorizontalScaling() / 100f;
        }
    }

    private final List<ShownString> shownStrings = new ArrayList<>();
    private List<Region> regions = List.of();
    private ContentStreamWriter writer;
    private ShownString currentString;
    private TextPosition lastPosition;
    private int depth;
    private boolean modified;

    /**
     * Creates an eraser, reusable for several pages.
     */
    PdfTextEraser() {
        super();
    }

    /**
     * Rewrites the content of a page without the glyphs lying in the regions.
     *
     * @param document the document holding the page
     * @param pageIndex the zero-based index of the page
     * @param pageRegions the regions to clear on that page
     * @return true if the page content was changed
     * @throws IOException if the page content cannot be read or written
     */
    boolean erase(PDDocument document, int pageIndex, List<Region> pageRegions) throws IOException {
        if (pageRegions == null || pageRegions.isEmpty()) {
            return false;
        }
        PDPage page = document.getPage(pageIndex);
        regions = pageRegions;
        modified = false;
        depth = 0;
        PDStream rewritten = new PDStream(document);
        try (OutputStream out = rewritten.createOutputStream(COSName.FLATE_DECODE)) {
            writer = new ContentStreamWriter(out);
            setStartPage(pageIndex + 1);
            setEndPage(pageIndex + 1);
            writeText(document, new StringWriter());
        } finally {
            writer = null;
        }
        if (modified) {
            page.setContents(rewritten);
        }
        return modified;
    }

    /**
     * Copies each operator of the page to the rewritten content, a show-text operator being
     * replaced when it draws glyphs to erase. Operators run on behalf of another one, such as
     * those of a form XObject, are processed but not copied.
     *
     * @param operator the operator read from the content stream
     * @param operands its operands
     * @throws IOException if the operator cannot be processed or written
     */
    @Override
    protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
        if (depth > 0 || writer == null) {
            super.processOperator(operator, operands);
            return;
        }
        shownStrings.clear();
        depth++;
        try {
            super.processOperator(operator, operands);
        } finally {
            depth--;
        }
        if (drawsOnlyErasedText(operator)) {
            modified = true;
            return;
        }
        COSArray rewritten = rewriteShowText(operator, operands);
        if (rewritten != null) {
            modified = true;
            writer.writeToken(rewritten);
            writer.writeToken(Operator.getOperator(OperatorName.SHOW_TEXT_ADJUSTED));
        } else {
            writer.writeTokens(operands);
            writer.writeToken(operator);
        }
    }

    /**
     * Tells whether an operator draws a form XObject whose whole text lies in the regions, such as the page total a
     * report engine keeps in a template of its own. Such a form is left out of the page; a form holding other text, or
     * no text at all like an image, is kept.
     *
     * @param operator the operator just processed
     * @return true if the operator must not be copied to the page
     */
    private boolean drawsOnlyErasedText(Operator operator) {
        if (!OperatorName.DRAW_OBJECT.equals(operator.getName()) || shownStrings.isEmpty()) {
            return false;
        }
        boolean erasedGlyph = false;
        for (ShownString shown : shownStrings) {
            if (shown.erased.contains(Boolean.FALSE)) {
                return false;
            }
            erasedGlyph = erasedGlyph || shown.erased.contains(Boolean.TRUE);
        }
        return erasedGlyph;
    }

    /**
     * Records the string shown and the text matrix once it is drawn.
     *
     * @param string the encoded string
     * @throws IOException if the string cannot be shown
     */
    @Override
    protected void showText(byte[] string) throws IOException {
        ShownString shown = new ShownString(string, getGraphicsState().getTextState());
        shownStrings.add(shown);
        currentString = shown;
        try {
            super.showText(string);
        } finally {
            currentString = null;
        }
        shown.end = getTextMatrix().clone();
    }

    /**
     * Records where each glyph of the current string starts and whether it lies in a region.
     *
     * @param textRenderingMatrix the text rendering matrix of the glyph
     * @param font the current font
     * @param code the character code of the glyph
     * @param displacement the displacement of the glyph
     * @throws IOException if the glyph cannot be shown
     */
    @Override
    protected void showGlyph(Matrix textRenderingMatrix, PDFont font, int code, Vector displacement) throws IOException {
        ShownString shown = currentString;
        if (shown != null) {
            shown.glyphStarts.add(getTextMatrix().clone());
        }
        lastPosition = null;
        super.showGlyph(textRenderingMatrix, font, code, displacement);
        if (shown != null) {
            shown.erased.add(lastPosition != null && isInRegion(lastPosition));
        }
    }

    /**
     * Keeps the position of the glyph being shown instead of collecting the page text.
     *
     * @param text the position of the glyph
     */
    @Override
    protected void processTextPosition(TextPosition text) {
        lastPosition = text;
    }

    /**
     * Tells whether a glyph lies in one of the regions to clear.
     *
     * @param position the position of the glyph
     * @return true if the glyph must be erased
     */
    private boolean isInRegion(TextPosition position) {
        for (Region region : regions) {
            if (region.contains(position)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Builds the operand of the show-text operator that replaces the given one, or returns null
     * when the operator draws nothing to erase and must be written as it is.
     *
     * @param operator the operator just processed
     * @param operands its operands
     * @return the array to show with the adjusted show-text operator, or null to keep the operator
     * @throws IOException if a string cannot be split into character codes
     */
    private COSArray rewriteShowText(Operator operator, List<COSBase> operands) throws IOException {
        if (operands.isEmpty() || shownStrings.stream().noneMatch(shown -> shown.erased.contains(Boolean.TRUE))) {
            return null;
        }
        List<COSBase> elements = new ArrayList<>();
        if (OperatorName.SHOW_TEXT.equals(operator.getName())) {
            elements.add(operands.get(0));
        } else if (OperatorName.SHOW_TEXT_ADJUSTED.equals(operator.getName()) && operands.get(0) instanceof COSArray array) {
            for (COSBase element : array) {
                elements.add(element);
            }
        } else {
            return null;
        }

        COSArray rewritten = new COSArray();
        int stringIndex = 0;
        for (COSBase element : elements) {
            if (element instanceof COSString) {
                if (stringIndex >= shownStrings.size() || !appendWithoutErasedGlyphs(shownStrings.get(stringIndex), rewritten)) {
                    return null;
                }
                stringIndex++;
            } else {
                rewritten.add(element);
            }
        }
        return stringIndex == shownStrings.size() ? rewritten : null;
    }

    /**
     * Appends a shown string to a show-text array, each run of erased glyphs being replaced by
     * the advance it took.
     *
     * @param shown the string as it was shown
     * @param target the array receiving the kept runs and the advances
     * @return false when the string cannot be split safely
     * @throws IOException if the string cannot be split into character codes
     */
    private boolean appendWithoutErasedGlyphs(ShownString shown, COSArray target) throws IOException {
        if (!shown.erased.contains(Boolean.TRUE)) {
            target.add(new COSString(shown.bytes));
            return true;
        }
        if (shown.font == null || shown.font.isVertical() || shown.fontSize == 0 || shown.horizontalScaling == 0 || shown.end == null
                || shown.glyphStarts.size() != shown.erased.size()) {
            return false;
        }

        List<Integer> codeLengths = readCodeLengths(shown);
        if (codeLengths.size() != shown.erased.size()) {
            return false;
        }

        ByteArrayOutputStream kept = new ByteArrayOutputStream();
        float erasedAdvance = 0;
        int offset = 0;
        for (int i = 0; i < codeLengths.size(); i++) {
            int length = codeLengths.get(i);
            if (Boolean.TRUE.equals(shown.erased.get(i))) {
                flushKept(kept, target);
                erasedAdvance += advance(shown, i);
            } else {
                erasedAdvance = flushAdvance(erasedAdvance, shown, target);
                kept.write(shown.bytes, offset, length);
            }
            offset += length;
        }
        flushKept(kept, target);
        flushAdvance(erasedAdvance, shown, target);
        return true;
    }

    /**
     * Gives the number of bytes of each character code of a shown string.
     *
     * @param shown the string as it was shown
     * @return the byte length of each code, in order
     * @throws IOException if a code cannot be read
     */
    private static List<Integer> readCodeLengths(ShownString shown) throws IOException {
        List<Integer> lengths = new ArrayList<>();
        try (InputStream in = new ByteArrayInputStream(shown.bytes)) {
            while (in.available() > 0) {
                int before = in.available();
                shown.font.readCode(in);
                lengths.add(before - in.available());
            }
        }
        return lengths;
    }

    /**
     * Moves the pending kept bytes to the array as one string.
     *
     * @param kept the pending bytes, emptied by the call
     * @param target the array being built
     */
    private static void flushKept(ByteArrayOutputStream kept, COSArray target) {
        if (kept.size() > 0) {
            target.add(new COSString(kept.toByteArray()));
            kept.reset();
        }
    }

    /**
     * Writes the pending advance of erased glyphs to the array as a text adjustment.
     *
     * @param erasedAdvance the pending advance, in text space
     * @param shown the string the glyphs belong to
     * @param target the array being built
     * @return the pending advance once written, always zero
     */
    private static float flushAdvance(float erasedAdvance, ShownString shown, COSArray target) {
        if (erasedAdvance != 0) {
            target.add(new COSFloat(-erasedAdvance * 1000f / (shown.fontSize * shown.horizontalScaling)));
        }
        return 0;
    }

    /**
     * Gives the displacement, in text space, the glyph at the given index added to the text matrix.
     *
     * @param shown the string as it was shown
     * @param index the index of the glyph in the string
     * @return the advance of the glyph
     */
    private static float advance(ShownString shown, int index) {
        Matrix start = shown.glyphStarts.get(index);
        Matrix next = index + 1 < shown.glyphStarts.size() ? shown.glyphStarts.get(index + 1) : shown.end;
        if (start.getScaleX() != 0) {
            return (next.getTranslateX() - start.getTranslateX()) / start.getScaleX();
        }
        if (start.getShearY() != 0) {
            return (next.getTranslateY() - start.getTranslateY()) / start.getShearY();
        }
        return 0;
    }
}
