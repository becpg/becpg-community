package fr.becpg.repo.report.pdf;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * Builds small PDF documents and reads back where their text ends up, for the tests of the report
 * aggregation.
 */
final class PdfTestSupport {

    static final String TOP_TEXT = "TOPEDGE";
    static final String BOTTOM_TEXT = "BOTTOMEDGE";

    /**
     * A word found on a page with the position of its first glyph.
     *
     * @param text the word
     * @param x the left of the first glyph
     * @param yFromTop the baseline, measured from the top of the page
     * @param direction the text direction in degrees
     * @param originX the origin of the first glyph in page space, from the left
     * @param originY the origin of the first glyph in page space, from the bottom
     */
    record Word(String text, float x, float yFromTop, float direction, float originX, float originY) {
    }

    private PdfTestSupport() {
    }

    static PDType1Font helvetica() {
        return new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    }

    /**
     * Creates a one-page document with a word flush with the top edge and another flush with the
     * bottom edge of the given box.
     */
    static PDDocument edgeToEdgeDocument(PDRectangle box, int rotation) throws IOException {
        PDDocument document = new PDDocument();
        PDPage page = new PDPage(box);
        page.setRotation(rotation);
        document.addPage(page);
        try (PDPageContentStream canvas = new PDPageContentStream(document, page)) {
            showText(canvas, TOP_TEXT, box.getLowerLeftX() + 20, box.getUpperRightY() - 12);
            showText(canvas, BOTTOM_TEXT, box.getLowerLeftX() + 20, box.getLowerLeftY() + 4);
        }
        return document;
    }

    static void showText(PDPageContentStream canvas, String text, float x, float y) throws IOException {
        canvas.beginText();
        canvas.setFont(helvetica(), 10);
        canvas.newLineAtOffset(x, y);
        canvas.showText(text);
        canvas.endText();
    }

    static byte[] toBytes(PDDocument document) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        document.save(out);
        return out.toByteArray();
    }

    static String text(PDDocument document, int pageIndex) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(pageIndex + 1);
        stripper.setEndPage(pageIndex + 1);
        return stripper.getText(document);
    }

    static List<Word> words(PDDocument document, int pageIndex) throws IOException {
        List<Word> words = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void writeString(String string, List<TextPosition> textPositions) throws IOException {
                StringBuilder current = new StringBuilder();
                TextPosition first = null;
                for (TextPosition position : textPositions) {
                    if (position.getUnicode().isBlank()) {
                        add(current, first);
                        first = null;
                    } else {
                        if (first == null) {
                            first = position;
                        }
                        current.append(position.getUnicode());
                    }
                }
                add(current, first);
            }

            private void add(StringBuilder current, TextPosition first) {
                if (first != null) {
                    words.add(new Word(current.toString(), first.getXDirAdj(), first.getYDirAdj(), first.getDir(), first.getTextMatrix().getTranslateX(),
                            first.getTextMatrix().getTranslateY()));
                }
                current.setLength(0);
            }
        };
        stripper.setStartPage(pageIndex + 1);
        stripper.setEndPage(pageIndex + 1);
        stripper.writeText(document, new StringWriter());
        return words;
    }

    static Word word(PDDocument document, int pageIndex, String text) throws IOException {
        for (Word word : words(document, pageIndex)) {
            if (word.text().equals(text)) {
                return word;
            }
        }
        throw new AssertionError("Word not found on page " + (pageIndex + 1) + ": " + text + " in " + words(document, pageIndex));
    }
}
