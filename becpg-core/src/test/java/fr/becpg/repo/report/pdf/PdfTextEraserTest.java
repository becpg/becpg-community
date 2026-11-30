package fr.becpg.repo.report.pdf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream;
import org.apache.pdfbox.util.Matrix;
import org.junit.Test;

import fr.becpg.repo.report.pdf.PdfTestSupport.Word;
import fr.becpg.repo.report.pdf.PdfTextEraser.Region;
import fr.becpg.repo.report.pdf.ReportPdfAggregator.TokenLocator;

/**
 * Tests that the text replaced by the aggregator is removed from the page content and that the
 * text around it does not move.
 */
public class PdfTextEraserTest {

    private static final String TOKEN = "{{page:Quality}}";
    private static final float DELTA = 0.05f;

    @Test
    public void tokenShownAloneIsRemoved() throws IOException {
        try (PDDocument document = documentWith(canvas -> {
            PdfTestSupport.showText(canvas, "ANNEX", 50, 700);
            PdfTestSupport.showText(canvas, TOKEN, 400, 700);
            PdfTestSupport.showText(canvas, "KEPT", 50, 650);
        })) {
            assertErased(document, "ANNEX", "KEPT");
        }
    }

    @Test
    public void tokenInsideAStringLeavesTheRestInPlace() throws IOException {
        try (PDDocument document = documentWith(canvas -> PdfTestSupport.showText(canvas, "ANNEX " + TOKEN + " TAIL", 50, 700))) {
            assertErased(document, "ANNEX", "TAIL");
        }
    }

    @Test
    public void tokenSplitInAnAdjustedArrayIsRemoved() throws IOException {
        try (PDDocument document = documentWith(canvas -> {
            canvas.beginText();
            canvas.setFont(PdfTestSupport.helvetica(), 10);
            canvas.newLineAtOffset(50, 700);
            canvas.showTextWithPositioning(new Object[] { "ANNEX {{pa", -120f, "ge:Qual", 40f, "ity}} TAIL" });
            canvas.endText();
        })) {
            assertErased(document, "ANNEX", "TAIL");
        }
    }

    @Test
    public void formHoldingOnlyErasedTextIsRemovedAndOtherFormsAreKept() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            PDFormXObject total = textForm(document, "987");
            PDFormXObject stamp = textForm(document, "STAMP");
            try (PDPageContentStream canvas = new PDPageContentStream(document, page)) {
                PdfTestSupport.showText(canvas, "Page 1 /", 440, 30);
                drawFormAt(canvas, total, 500, 30);
                drawFormAt(canvas, stamp, 50, 400);
            }
            Word totalWord = PdfTestSupport.word(document, 0, "987");

            assertTrue(new PdfTextEraser().erase(document, 0, List.of(new Region(430, 530, totalWord.yFromTop(), 2))));

            try (PDDocument reloaded = Loader.loadPDF(PdfTestSupport.toBytes(document))) {
                String text = PdfTestSupport.text(reloaded, 0);
                assertFalse(text, text.contains("987") || text.contains("Page"));
                assertTrue(text, text.contains("STAMP"));
            }
        }
    }

    private static PDFormXObject textForm(PDDocument document, String text) throws IOException {
        PDAppearanceStream form = new PDAppearanceStream(document);
        form.setBBox(new PDRectangle(60, 14));
        form.setResources(new PDResources());
        try (PDPageContentStream canvas = new PDPageContentStream(document, form)) {
            PdfTestSupport.showText(canvas, text, 0, 2);
        }
        return form;
    }

    private static void drawFormAt(PDPageContentStream canvas, PDFormXObject form, float x, float y) throws IOException {
        canvas.saveGraphicsState();
        canvas.transform(Matrix.getTranslateInstance(x, y));
        canvas.drawForm(form);
        canvas.restoreGraphicsState();
    }

    @Test
    public void pageWithoutTextInTheRegionIsLeftUntouched() throws IOException {
        try (PDDocument document = documentWith(canvas -> PdfTestSupport.showText(canvas, "KEPT", 50, 700))) {
            byte[] before = document.getPage(0).getContents().readAllBytes();
            boolean modified = new PdfTextEraser().erase(document, 0, List.of(new Region(300, 400, 142, 2)));
            assertFalse(modified);
            assertEquals(new String(before), new String(document.getPage(0).getContents().readAllBytes()));
        }
    }

    @Test
    public void noRegionMeansNoChange() throws IOException {
        try (PDDocument document = documentWith(canvas -> PdfTestSupport.showText(canvas, TOKEN, 50, 700))) {
            assertFalse(new PdfTextEraser().erase(document, 0, List.of()));
            assertTrue(PdfTestSupport.text(document, 0).contains(TOKEN));
        }
    }

    private static void assertErased(PDDocument document, String... keptWords) throws IOException {
        List<Word> expected = new ArrayList<>();
        for (String kept : keptWords) {
            expected.add(PdfTestSupport.word(document, 0, kept));
        }
        List<Region> regions = new ArrayList<>();
        for (TokenLocator.FoundToken token : new TokenLocator().findTokens(document)) {
            regions.add(new Region(token.x, token.x + token.width, token.y, 2));
        }
        assertEquals(1, regions.size());

        assertTrue(new PdfTextEraser().erase(document, 0, regions));

        try (PDDocument reloaded = Loader.loadPDF(PdfTestSupport.toBytes(document))) {
            String text = PdfTestSupport.text(reloaded, 0);
            assertFalse(text, text.contains("{{") || text.contains("page:") || text.contains("}}"));
            for (Word word : expected) {
                Word actual = PdfTestSupport.word(reloaded, 0, word.text());
                assertEquals(word.text(), word.x(), actual.x(), DELTA);
                assertEquals(word.text(), word.yFromTop(), actual.yFromTop(), DELTA);
            }
        }
    }

    @FunctionalInterface
    private interface PageDrawer {
        void draw(PDPageContentStream canvas) throws IOException;
    }

    private static PDDocument documentWith(PageDrawer drawer) throws IOException {
        PDDocument document = new PDDocument();
        PDPage page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        try (PDPageContentStream canvas = new PDPageContentStream(document, page)) {
            drawer.draw(canvas);
        }
        try (document) {
            return Loader.loadPDF(PdfTestSupport.toBytes(document));
        }
    }
}
