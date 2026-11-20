package fr.becpg.repo.report.pdf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.Test;

import fr.becpg.repo.report.pdf.PdfTestSupport.Word;
import fr.becpg.repo.report.pdf.ReportPdfAggregator.AnnexDocument;
import fr.becpg.repo.report.pdf.ReportPdfAggregator.AnnexSection;
import fr.becpg.repo.report.pdf.ReportPdfAggregator.ComponentHeadingStyle;
import fr.becpg.repo.report.pdf.ReportPdfAggregator.HeaderModel;
import fr.becpg.repo.report.pdf.ReportPdfAggregator.PaginationModel;

/**
 * Tests the assembly of an aggregated report: annex pages kept clear of the header, component
 * heading on request only, table of contents entries of annexes sharing a key, replaced text
 * removed and default placeholder.
 */
public class ReportPdfAggregatorTest {

    private static final String PACKAGING = "rep:reportTplAssoc|rep:reportKinds=PackagingSheet";
    private static final String QUALITY = "bcpg:documentTypeRef|cm:name=QualityDocuments";
    private static final String COMPONENT = "Shortcrust";
    private static final String HEADING = "> " + COMPONENT.toUpperCase();
    private static final String OLD_TOTAL = "987";
    private static final String PRINT_DATE = "19/11/2026";
    private static final int ANNEX_PAGE = 3;

    @Test
    public void externalAnnexPageStaysClearOfHeaderAndFooter() throws Exception {
        try (PDDocument result = assemble(true)) {
            assertEquals(4, result.getNumberOfPages());
            PDRectangle mediaBox = result.getPage(ANNEX_PAGE).getMediaBox();
            assertEquals(PDRectangle.A4.getHeight(), mediaBox.getHeight(), 0.5f);

            Word top = PdfTestSupport.word(result, ANNEX_PAGE, PdfTestSupport.TOP_TEXT);
            Word bottom = PdfTestSupport.word(result, ANNEX_PAGE, PdfTestSupport.BOTTOM_TEXT);
            Word heading = PdfTestSupport.word(result, ANNEX_PAGE, ">");
            Word title = PdfTestSupport.word(result, ANNEX_PAGE, "SPECIFICATION");
            Word pagination = PdfTestSupport.word(result, ANNEX_PAGE, "Page");

            assertTrue("document starts below the heading", top.yFromTop() - 10 > heading.yFromTop());
            assertTrue("heading is below the header", heading.yFromTop() > title.yFromTop());
            assertTrue("document ends above the footer", bottom.yFromTop() < pagination.yFromTop() - 10);
        }
    }

    @Test
    public void componentHeadingIsStampedOnRequestOnly() throws Exception {
        try (PDDocument withHeading = assemble(true); PDDocument withoutHeading = assemble(false)) {
            assertTrue(PdfTestSupport.text(withHeading, ANNEX_PAGE).contains(HEADING));
            assertFalse(PdfTestSupport.text(withoutHeading, ANNEX_PAGE).contains(HEADING));

            Word top = PdfTestSupport.word(withoutHeading, ANNEX_PAGE, PdfTestSupport.TOP_TEXT);
            assertTrue("document starts below the header at " + top.yFromTop(), top.yFromTop() - 10 >= 60);
            assertTrue("less room is reserved without a heading", top.yFromTop() < PdfTestSupport.word(withHeading, ANNEX_PAGE, PdfTestSupport.TOP_TEXT).yFromTop());
        }
    }

    @Test
    public void annexesSharingAKeyGetTheirOwnPageInTheTableOfContents() throws Exception {
        try (PDDocument result = assemble(true)) {
            assertEquals("2", wordRightOf(result, "PRIMARY"));
            assertEquals("3", wordRightOf(result, "SECONDARY"));
            assertEquals("4", wordRightOf(result, "QUALITY"));
        }
    }

    @Test
    public void placeholderRepeatedForAnAnnexPointsToTheSamePage() throws Exception {
        try (PDDocument result = assemble(true)) {
            assertEquals("4", wordRightOf(result, "REPEAT"));
        }
        List<AnnexSection> ranked = List.of(new AnnexSection(QUALITY, "Quality documents", List.of(externalDocument()), null, false, 0));
        byte[] assembled = ReportPdfAggregator.assemble(body(), ranked, null, null, null, Map.of(), null, null, null, null);
        try (PDDocument result = Loader.loadPDF(assembled)) {
            assertEquals("2", wordRightOf(result, "QUALITY"));
            assertEquals("2", wordRightOf(result, "REPEAT"));
        }
    }

    @Test
    public void disabledHeaderIsNotStampedAndLeavesTheTopOfThePageToTheAnnex() throws Exception {
        try (PDDocument result = assemble(false, null, false)) {
            String text = PdfTestSupport.text(result, ANNEX_PAGE);
            assertFalse(text, text.contains("TECHNICAL SPECIFICATION"));
            assertTrue(text, text.contains("Page 4 / 4"));
            Word top = PdfTestSupport.word(result, ANNEX_PAGE, PdfTestSupport.TOP_TEXT);
            assertTrue("document starts at the top of the page, at " + top.yFromTop(), top.yFromTop() < 20);
        }
    }

    @Test
    public void annexLeftOutOfTheReportHasNoPageInTheTableOfContents() throws Exception {
        List<AnnexSection> sections = new ArrayList<>();
        sections.add(new AnnexSection(PACKAGING, "Secondary packaging", new ArrayList<>(), "Secondary packaging to annex", true, 1));
        sections.add(new AnnexSection(QUALITY, "Quality documents", List.of(externalDocument()), null, false, 0));
        byte[] assembled = ReportPdfAggregator.assemble(body(), sections, null, null, null, Map.of(), null, null, null, null);
        try (PDDocument result = Loader.loadPDF(assembled)) {
            assertEquals("N/A", wordRightOf(result, "PRIMARY"));
            assertEquals("2", wordRightOf(result, "SECONDARY"));
            assertEquals("3", wordRightOf(result, "QUALITY"));
        }
    }

    @Test
    public void replacedTextIsRemovedFromThePages() throws Exception {
        try (PDDocument result = assemble(true)) {
            for (int i = 0; i < result.getNumberOfPages(); i++) {
                String text = PdfTestSupport.text(result, i);
                assertFalse(text, text.contains("{{page:"));
                assertFalse(text, text.contains("Page :"));
                assertFalse(text, text.contains(OLD_TOTAL));
                assertTrue(text, text.contains("Page " + (i + 1) + " / 4"));
            }
            assertTrue(PdfTestSupport.text(result, 0).contains("BODYTEXT"));
            assertTrue(PdfTestSupport.text(result, 0).contains("Copyright"));
            assertTrue(PdfTestSupport.text(result, 0).contains(PRINT_DATE));
        }
    }

    @Test
    public void annexWithoutPlaceholderGetsTheDefaultOne() throws Exception {
        try (PDDocument result = assemble(true)) {
            assertTrue(PdfTestSupport.text(result, 1).contains("Primary packaging to annex"));
            assertTrue(PdfTestSupport.text(result, 2).contains(ReportPdfAggregator.DEFAULT_PLACEHOLDER_TEXT));
        }
        try (PDDocument result = assemble(true, Map.of(ReportPdfAggregator.DEFAULT_PLACEHOLDER_KEY, "Document a annexer"))) {
            assertTrue(PdfTestSupport.text(result, 2).contains("Document a annexer"));
        }
    }

    @Test
    public void annexPagesAreLeftAsTheyAreWithoutHeaderNorPagination() throws Exception {
        List<AnnexSection> sections = List.of(new AnnexSection(QUALITY, "Quality", List.of(externalDocument()), null, false));
        byte[] assembled = ReportPdfAggregator.assemble(body(), sections, null, null, null, Map.of(), null, null, null, null);
        try (PDDocument result = Loader.loadPDF(assembled)) {
            Word top = PdfTestSupport.word(result, 1, PdfTestSupport.TOP_TEXT);
            assertEquals(12f, top.yFromTop(), 0.5f);
        }
    }

    private static String wordRightOf(PDDocument document, String label) throws IOException {
        Word anchor = PdfTestSupport.word(document, 0, label);
        Word closest = null;
        for (Word word : PdfTestSupport.words(document, 0)) {
            if (Math.abs(word.yFromTop() - anchor.yFromTop()) < 3 && word.x() > 350 && (closest == null || word.x() > closest.x())) {
                closest = word;
            }
        }
        return closest != null ? closest.text() : null;
    }

    private static PDDocument assemble(boolean componentHeading) throws Exception {
        return assemble(componentHeading, null);
    }

    private static PDDocument assemble(boolean componentHeading, Map<String, String> customI18n) throws Exception {
        return assemble(componentHeading, customI18n, true);
    }

    private static PDDocument assemble(boolean componentHeading, Map<String, String> customI18n, boolean headerEnabled) throws Exception {
        List<AnnexSection> sections = new ArrayList<>();
        sections.add(new AnnexSection(PACKAGING, "Primary packaging", new ArrayList<>(), "Primary packaging to annex", true));
        sections.add(new AnnexSection(PACKAGING, "Secondary packaging", new ArrayList<>(), null, true));
        sections.add(new AnnexSection(QUALITY, "Quality documents", List.of(externalDocument()), null, componentHeading));

        HeaderModel header = new HeaderModel();
        header.setTitle("TECHNICAL SPECIFICATION");
        header.setEnabled(headerEnabled);
        PaginationModel pagination = new PaginationModel();
        pagination.setEnabled(true);

        byte[] assembled = ReportPdfAggregator.assemble(body(), sections, header, new ComponentHeadingStyle(), null, Map.of(), null, pagination,
                customI18n, null);
        return Loader.loadPDF(assembled);
    }

    private static AnnexDocument externalDocument() throws IOException {
        try (PDDocument document = PdfTestSupport.edgeToEdgeDocument(PDRectangle.A4, 0)) {
            return new AnnexDocument(COMPONENT, PdfTestSupport.toBytes(document));
        }
    }

    private static byte[] body() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream canvas = new PDPageContentStream(document, page)) {
                PdfTestSupport.showText(canvas, "BODYTEXT", 50, 780);
                PdfTestSupport.showText(canvas, "PRIMARY", 50, 700);
                PdfTestSupport.showText(canvas, "{{page:PackagingSheet}}", 400, 700);
                PdfTestSupport.showText(canvas, "SECONDARY", 50, 680);
                PdfTestSupport.showText(canvas, "{{page:PackagingSheet}}", 400, 680);
                PdfTestSupport.showText(canvas, "QUALITY", 50, 660);
                PdfTestSupport.showText(canvas, "{{page:QualityDocuments}}", 400, 660);
                PdfTestSupport.showText(canvas, "REPEAT", 50, 640);
                PdfTestSupport.showText(canvas, "{{page:QualityDocuments}}", 400, 640);
                PdfTestSupport.showText(canvas, "Copyright", 250, 30);
                PdfTestSupport.showText(canvas, PRINT_DATE, 350, 30);
                PdfTestSupport.showText(canvas, "Page :", 440, 30);
                PdfTestSupport.showText(canvas, "1", 484, 30);
                PdfTestSupport.showText(canvas, "/", 505, 30);
                PdfTestSupport.showText(canvas, OLD_TOTAL, 526, 30);
            }
            return PdfTestSupport.toBytes(document);
        }
    }

    @Test
    public void loadingAnEmptyPdfFailsInsteadOfReturningNull() {
        assertThrows(IOException.class, () -> ReportPdfAggregator.loadPdf(new byte[0]));
    }

    @Test
    public void loadingAMissingPdfFailsInsteadOfReturningNull() {
        assertThrows(IOException.class, () -> ReportPdfAggregator.loadPdf(null));
    }
}
