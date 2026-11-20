package fr.becpg.repo.report.pdf;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.io.StringWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionGoTo;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import fr.becpg.repo.helper.MessageHelper;

public class ReportPdfAggregator {

    private static final Log logger = LogFactory.getLog(ReportPdfAggregator.class);

    private static final String EMPTY_PDF_MESSAGE = "The PDF content is empty";

    public static final String DEFAULT_FONT_ARIAL = "Arial";
    public static final String DEFAULT_FONT_ARIAL_BOLD = "Arial-Bold";
    public static final String DEFAULT_COLOR_PRIMARY = "#1F3864";
    public static final String DEFAULT_COLOR_SECONDARY = "#404040";
    public static final String DEFAULT_COLOR_MUTED = "#808080";
    public static final String DEFAULT_COLOR_BLACK = "#000000";
    public static final String DEFAULT_PREFIX_HEADING = "> ";
    public static final String DEFAULT_MIMETYPE_PDF = "application/pdf";
    public static final String DEFAULT_PLACEHOLDER_KEY = "becpg.report.aggregate.annex.placeholder";
    public static final String DEFAULT_PLACEHOLDER_TEXT = "Document to be annexed";

    private static final float TOKEN_LINE_TOLERANCE_Y = 2.0f;

    public static final Color COLOR_PRIMARY = parseColor(DEFAULT_COLOR_PRIMARY, new Color(31, 56, 100));
    public static final Color COLOR_SECONDARY = parseColor(DEFAULT_COLOR_SECONDARY, Color.DARK_GRAY);
    public static final Color COLOR_MUTED = parseColor(DEFAULT_COLOR_MUTED, Color.GRAY);
    public static final Color COLOR_BLACK = parseColor(DEFAULT_COLOR_BLACK, Color.BLACK);

    private static Color parseColor(String colorHex, Color defaultColor) {
        if (colorHex == null || colorHex.trim().isEmpty()) {
            return defaultColor;
        }
        try {
            String trimmed = colorHex.trim();
            if (!trimmed.startsWith("#") && !trimmed.startsWith("0x")) {
                trimmed = "#" + trimmed;
            }
            return Color.decode(trimmed);
        } catch (Exception e) {
            logger.warn("Could not decode color '" + colorHex + "', using fallback color: " + defaultColor);
            return defaultColor;
        }
    }

    private static PDType1Font resolveFont(String fontName, boolean bold) {
        if (fontName != null) {
            String lower = fontName.toLowerCase();
            if (lower.contains("times")) {
                return new PDType1Font(bold ? Standard14Fonts.FontName.TIMES_BOLD : Standard14Fonts.FontName.TIMES_ROMAN);
            }
            if (lower.contains("courier")) {
                return new PDType1Font(bold ? Standard14Fonts.FontName.COURIER_BOLD : Standard14Fonts.FontName.COURIER);
            }
            if (lower.contains("bold")) {
                bold = true;
            }
        }
        return new PDType1Font(bold ? Standard14Fonts.FontName.HELVETICA_BOLD : Standard14Fonts.FontName.HELVETICA);
    }

    /**
     * Loads a PDF document.
     *
     * @param pdfBytes the content of the PDF
     * @return the loaded document, never null
     * @throws IOException if the content is empty or is not a readable PDF
     */
    public static PDDocument loadPdf(byte[] pdfBytes) throws IOException {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IOException(EMPTY_PDF_MESSAGE);
        }
        return Loader.loadPDF(new RandomAccessReadBuffer(pdfBytes));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class HeaderModel implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean enabled = true;
        private String logo;
        private String title;
        private String subtitle;
        private String date;
        private Integer startNumberingAt = 1;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getLogo() { return logo; }
        public void setLogo(String logo) { this.logo = logo; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getSubtitle() { return subtitle; }
        public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
        public String getDate() { return date; }
        public void setDate(String date) { this.date = date; }
        public Integer getStartNumberingAt() { return startNumberingAt; }
        public void setStartNumberingAt(Integer startNumberingAt) { this.startNumberingAt = startNumberingAt; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ComponentHeadingStyle implements Serializable {
        private static final long serialVersionUID = 1L;
        private String font = DEFAULT_FONT_ARIAL_BOLD;
        private Integer size = 11;
        private String color = DEFAULT_COLOR_PRIMARY;
        private String prefix = DEFAULT_PREFIX_HEADING;

        public String getFont() { return font; }
        public void setFont(String font) { this.font = font; }
        public Integer getSize() { return size; }
        public void setSize(Integer size) { this.size = size; }
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
        public String getPrefix() { return prefix; }
        public void setPrefix(String prefix) { this.prefix = prefix; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AnnexConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private String annexIdResolver;
        private String title;
        private String scope;
        private boolean recurse;
        private List<String> componentTypes;
        private boolean componentHeading = true;
        private String sort;
        private boolean dedup = true;
        private List<String> mimeTypes = Collections.singletonList(DEFAULT_MIMETYPE_PDF);
        private String emptyPlaceholder;
        private boolean required = false;
        private String pkgLevel;

        public static String extractKeyFromAnnexIdResolver(String annexIdResolver) {
            if (annexIdResolver == null || annexIdResolver.trim().isEmpty()) {
                return null;
            }
            int eqIdx = annexIdResolver.indexOf('=');
            if (eqIdx != -1 && eqIdx < annexIdResolver.length() - 1) {
                return annexIdResolver.substring(eqIdx + 1).trim();
            }
            return annexIdResolver.trim();
        }

        public String getAnnexIdResolver() { return annexIdResolver; }
        public void setAnnexIdResolver(String annexIdResolver) { this.annexIdResolver = annexIdResolver; }
        public String getAnnexKey() { return extractKeyFromAnnexIdResolver(annexIdResolver); }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getScope() { return scope; }
        public void setScope(String scope) { this.scope = scope; }
        public boolean isRecurse() { return recurse; }
        public void setRecurse(boolean recurse) { this.recurse = recurse; }
        public List<String> getComponentTypes() { return componentTypes; }
        public void setComponentTypes(List<String> componentTypes) { this.componentTypes = componentTypes; }
        public boolean isComponentHeading() { return componentHeading; }
        public void setComponentHeading(boolean componentHeading) { this.componentHeading = componentHeading; }
        public String getSort() { return sort; }
        public void setSort(String sort) { this.sort = sort; }
        public boolean isDedup() { return dedup; }
        public void setDedup(boolean dedup) { this.dedup = dedup; }
        public List<String> getMimeTypes() { return mimeTypes; }
        public void setMimeTypes(List<String> mimeTypes) { this.mimeTypes = mimeTypes; }
        public String getEmptyPlaceholder() { return emptyPlaceholder; }
        public void setEmptyPlaceholder(String emptyPlaceholder) { this.emptyPlaceholder = emptyPlaceholder; }
        public boolean isRequired() { return required; }
        public void setRequired(boolean required) { this.required = required; }
        public String getPkgLevel() { return pkgLevel; }
        public void setPkgLevel(String pkgLevel) { this.pkgLevel = pkgLevel; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TableOfContentsModel implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean enabled = false;
        private String title = "TABLE OF CONTENTS";
        private String font = DEFAULT_FONT_ARIAL_BOLD;
        private Integer size = 16;
        private String color = DEFAULT_COLOR_PRIMARY;
        private Integer position = 0;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getFont() { return font; }
        public void setFont(String font) { this.font = font; }
        public Integer getSize() { return size; }
        public void setSize(Integer size) { this.size = size; }
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
        public Integer getPosition() { return position != null ? position : 0; }
        public void setPosition(Integer position) { this.position = position; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PaginationModel implements Serializable {
        private static final long serialVersionUID = 1L;
        private boolean enabled = false;
        private String format = "Page ${page} / ${total}";
        private Integer startNumberingAt = 1;
        private String font = DEFAULT_FONT_ARIAL;
        private Integer size = 8;
        private String color = DEFAULT_COLOR_SECONDARY;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getFormat() { return format; }
        public void setFormat(String format) { this.format = format; }
        public Integer getStartNumberingAt() { return startNumberingAt != null ? startNumberingAt : 1; }
        public void setStartNumberingAt(Integer startNumberingAt) { this.startNumberingAt = startNumberingAt; }
        public String getFont() { return font; }
        public void setFont(String font) { this.font = font; }
        public Integer getSize() { return size; }
        public void setSize(Integer size) { this.size = size; }
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PlaceholderStyle implements Serializable {
        private static final long serialVersionUID = 1L;
        private String font = DEFAULT_FONT_ARIAL_BOLD;
        private Integer size = 9;
        private String color = DEFAULT_COLOR_BLACK;

        public String getFont() { return font; }
        public void setFont(String font) { this.font = font; }
        public Integer getSize() { return size; }
        public void setSize(Integer size) { this.size = size; }
        public String getColor() { return color; }
        public void setColor(String color) { this.color = color; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AggregateReportConfig implements Serializable {
        private static final long serialVersionUID = 1L;
        private HeaderModel header;
        private TableOfContentsModel tableOfContents;
        private PaginationModel pagination;
        private ComponentHeadingStyle componentHeadingStyle;
        private PlaceholderStyle placeholderStyle;
        private List<AnnexConfig> annexes;

        public HeaderModel getHeader() { return header; }
        public void setHeader(HeaderModel header) { this.header = header; }
        public TableOfContentsModel getTableOfContents() { return tableOfContents; }
        public void setTableOfContents(TableOfContentsModel tableOfContents) { this.tableOfContents = tableOfContents; }
        public PaginationModel getPagination() { return pagination; }
        public void setPagination(PaginationModel pagination) { this.pagination = pagination; }
        public ComponentHeadingStyle getComponentHeadingStyle() { return componentHeadingStyle; }
        public void setComponentHeadingStyle(ComponentHeadingStyle componentHeadingStyle) { this.componentHeadingStyle = componentHeadingStyle; }
        public PlaceholderStyle getPlaceholderStyle() { return placeholderStyle; }
        public void setPlaceholderStyle(PlaceholderStyle placeholderStyle) { this.placeholderStyle = placeholderStyle; }
        public List<AnnexConfig> getAnnexes() { return annexes; }
        public void setAnnexes(List<AnnexConfig> annexes) { this.annexes = annexes; }
    }

    public static class AnnexDocument {
        private final String componentName;
        private final byte[] pdfBytes;
        private boolean metadataLoaded = false;
        private boolean isBeCPGDoc = false;
        private int pageCount = 0;
        private List<PageNumberLocator.FoundPageNumber> locatedPageNumbers = Collections.emptyList();

        public AnnexDocument(String componentName, byte[] pdfBytes) {
            this.componentName = componentName;
            this.pdfBytes = pdfBytes;
        }

        private synchronized void ensureMetadataLoaded() {
            if (metadataLoaded) {
                return;
            }
            if (pdfBytes != null && pdfBytes.length > 0) {
                try (PDDocument doc = loadDocumentOrConvertImage(pdfBytes)) {
                    if (doc != null) {
                        this.pageCount = doc.getNumberOfPages();
                        this.isBeCPGDoc = inspectBeCPGDoc(doc);
                        if (this.isBeCPGDoc && this.pageCount > 0) {
                            PageNumberLocator pageNumLocator = new PageNumberLocator();
                            this.locatedPageNumbers = pageNumLocator.locatePageNumbers(doc);
                        }
                    }
                } catch (Exception e) {
                    this.pageCount = 0;
                }
            }
            this.metadataLoaded = true;
        }

        private static boolean inspectBeCPGDoc(PDDocument doc) {
            try {
                if (doc.getDocumentInformation() != null) {
                    String producer = doc.getDocumentInformation().getProducer();
                    String creator = doc.getDocumentInformation().getCreator();
                    if ((producer != null && (producer.contains("BIRT") || producer.contains("beCPG")))
                            || (creator != null && (creator.contains("BIRT") || creator.contains("beCPG")))) {
                        return true;
                    }
                }
                if (doc.getNumberOfPages() > 0) {
                    PDFTextStripper stripper = new PDFTextStripper();
                    stripper.setStartPage(1);
                    stripper.setEndPage(1);
                    String text = stripper.getText(doc);
                    if (text != null && text.contains("beCPG")) {
                        return true;
                    }
                }
            } catch (Exception e) {
                // ignore
            }
            return false;
        }

        public String getComponentName() { return componentName; }
        public byte[] getPdfBytes() { return pdfBytes; }
        public boolean isBeCPGDoc() {
            ensureMetadataLoaded();
            return isBeCPGDoc;
        }

        public int getPageCount() {
            ensureMetadataLoaded();
            return pageCount;
        }

        public List<PageNumberLocator.FoundPageNumber> getLocatedPageNumbers() {
            ensureMetadataLoaded();
            return locatedPageNumbers;
        }
    }

    public static class AnnexSection {
        private final String annexIdResolver;
        private final String title;
        private final List<AnnexDocument> documents;
        private final String emptyPlaceholder;
        private final boolean componentHeading;
        private final int keyOccurrence;

        public AnnexSection(String annexIdResolver, String title, List<AnnexDocument> documents) {
            this(annexIdResolver, title, documents, null);
        }

        public AnnexSection(String annexIdResolver, String title, List<AnnexDocument> documents, String emptyPlaceholder) {
            this(annexIdResolver, title, documents, emptyPlaceholder, true);
        }

        /**
         * Creates an annex section.
         *
         * @param annexIdResolver the resolver that selects the documents of the annex
         * @param title the title of the annex
         * @param documents the documents to insert
         * @param emptyPlaceholder the text shown when the annex has no document
         * @param componentHeading whether the component name is stamped on the first page of each external document
         */
        public AnnexSection(String annexIdResolver, String title, List<AnnexDocument> documents, String emptyPlaceholder, boolean componentHeading) {
            this(annexIdResolver, title, documents, emptyPlaceholder, componentHeading, -1);
        }

        /**
         * Creates an annex section that knows its rank among the configured annexes sharing its key.
         *
         * @param annexIdResolver the resolver that selects the documents of the annex
         * @param title the title of the annex
         * @param documents the documents to insert
         * @param emptyPlaceholder the text shown when the annex has no document
         * @param componentHeading whether the component name is stamped on the first page of each external document
         * @param keyOccurrence the zero-based rank of the annex among the configured annexes with the same key, which
         *            is the rank of its page placeholder in the table of contents, or -1 to use the order of the sections
         */
        public AnnexSection(String annexIdResolver, String title, List<AnnexDocument> documents, String emptyPlaceholder, boolean componentHeading,
                int keyOccurrence) {
            this.annexIdResolver = annexIdResolver;
            this.title = title;
            this.documents = documents;
            this.emptyPlaceholder = emptyPlaceholder;
            this.componentHeading = componentHeading;
            this.keyOccurrence = keyOccurrence;
        }

        public String getAnnexIdResolver() { return annexIdResolver; }
        public String getAnnexKey() { return AnnexConfig.extractKeyFromAnnexIdResolver(annexIdResolver); }
        public String getTitle() { return title; }
        public List<AnnexDocument> getDocuments() { return documents; }
        public String getEmptyPlaceholder() { return emptyPlaceholder; }
        public boolean isComponentHeading() { return componentHeading; }
        public int getKeyOccurrence() { return keyOccurrence; }
    }

    private static class InsertionPoint {
        private AnnexSection section;
        private int bodyPage;
    }

    private static class MergePart {
        private boolean isBody;
        private int bodyStart;
        private int bodyEnd;
        private AnnexSection section;
        private byte[] generatedPlaceholder;
    }

    public static class TokenLocator extends PDFTextStripper {
        public static class FoundToken {
            public String token;
            public int pageIndex;
            public float x;
            public float y;
            public float width;
            public float height;
        }

        private final List<FoundToken> foundTokens = new ArrayList<>();
        private int currentPageIndex = 0;

        public TokenLocator() throws IOException {
            super();
        }

        public List<FoundToken> findTokens(PDDocument document) throws IOException {
            int numPages = document.getNumberOfPages();
            if (logger.isDebugEnabled()) {
                logger.debug("[TokenLocator] Scanning " + numPages + " pages for ToC placeholders {{page:key}}...");
            }
            for (int i = 0; i < numPages; i++) {
                currentPageIndex = i;
                setStartPage(i + 1);
                setEndPage(i + 1);
                Writer dummy = new StringWriter();
                writeText(document, dummy);
            }
            if (logger.isDebugEnabled()) {
                logger.debug("[TokenLocator] Scan complete. Total placeholders found: " + foundTokens.size());
            }
            return foundTokens;
        }

        @Override
        protected void writeString(String string, List<TextPosition> textPositions) throws IOException {
            int start = 0;
            while ((start = string.indexOf("{{page:", start)) != -1) {
                int end = string.indexOf("}}", start);
                if (end != -1 && end > start) {
                    String token = string.substring(start, end + 2);
                    if (logger.isDebugEnabled()) {
                        logger.debug("[TokenLocator] Found token text: " + token + " on page index " + currentPageIndex);
                    }

                    if (start < textPositions.size()) {
                        TextPosition firstChar = textPositions.get(start);
                        TextPosition lastChar = textPositions.get(Math.min(end + 1, textPositions.size() - 1));

                        FoundToken ft = new FoundToken();
                        ft.token = token;
                        ft.pageIndex = currentPageIndex;
                        ft.x = firstChar.getXDirAdj();
                        ft.y = firstChar.getYDirAdj();
                        ft.width = lastChar.getXDirAdj() + lastChar.getWidthDirAdj() - firstChar.getXDirAdj();
                        ft.height = firstChar.getHeightDir();

                        foundTokens.add(ft);
                    }
                    start = end + 2;
                } else {
                    break;
                }
            }
        }
    }

    public static class PageNumberLocator extends PDFTextStripper {
        public static final float MAX_FOOTER_Y = 80.0f;
        public static final float FOOTER_LINE_TOLERANCE_Y = 5.0f;
        public static final float FOOTER_GAP_TOLERANCE_X = 15.0f;
        public static final float FOOTER_NUMBER_GAP_TOLERANCE_X = 30.0f;
        public static final float DEFAULT_MASK_PADDING = 6.0f;
        private static final Pattern PAGE_NUMBER_PATTERN = Pattern.compile("(?i)(?:^|\\s)\\d{1,4}\\s*(?:/|of)\\s*\\d{1,4}(?!/\\d)(?:\\s|$|[.,;])");
        private static final Pattern PAGE_NUMBER_PART_PATTERN = Pattern.compile("\\d{1,4}|/|:");

        public static class FoundPageNumber {
            public int pageIndex;
            public float x;
            public float y;
            public float width;
            public float height;
        }

        private static class FooterTextFragment {
            String text;
            float minX;
            float maxX;
            float yFromBottom;
            float height;
        }

        private final List<FoundPageNumber> pageNumbers = new ArrayList<>();
        private final List<FooterTextFragment> currentPageFragments = new ArrayList<>();
        private int currentPageIndex = 0;
        private float currentPageHeight = 842.0f;
        private int currentPageCount = 1;

        public PageNumberLocator() throws IOException {
        }

        public List<FoundPageNumber> locatePageNumbers(PDDocument document) throws IOException {
            this.currentPageCount = document.getNumberOfPages();
            for (int i = 0; i < currentPageCount; i++) {
                currentPageIndex = i;
                currentPageFragments.clear();
                setStartPage(i + 1);
                setEndPage(i + 1);
                PDPage page = document.getPage(i);
                currentPageHeight = page.getMediaBox().getHeight();
                Writer dummy = new StringWriter();
                writeText(document, dummy);
                processPageFooterFragments();
            }
            return pageNumbers;
        }

        @Override
        protected void writeString(String string, List<TextPosition> textPositions) throws IOException {
            if (string != null && textPositions != null && !textPositions.isEmpty()) {
                TextPosition firstChar = textPositions.get(0);
                float yFromBottom = currentPageHeight - firstChar.getYDirAdj();
                if (yFromBottom <= MAX_FOOTER_Y) {
                    TextPosition lastChar = textPositions.get(textPositions.size() - 1);
                    float minX = firstChar.getXDirAdj();
                    float maxX = lastChar.getXDirAdj() + lastChar.getWidthDirAdj();
                    if (maxX <= minX) {
                        maxX = minX + firstChar.getWidthDirAdj();
                    }
                    FooterTextFragment fragment = new FooterTextFragment();
                    fragment.text = string;
                    fragment.minX = minX;
                    fragment.maxX = maxX;
                    fragment.yFromBottom = yFromBottom;
                    fragment.height = firstChar.getHeightDir();
                    currentPageFragments.add(fragment);
                }
            }
        }

        private void processPageFooterFragments() {
            if (currentPageFragments.isEmpty()) {
                return;
            }
            List<FooterTextFragment> pageKeyFragments = findPageKeyFragments();
            Set<FooterTextFragment> processed = new HashSet<>();

            for (FooterTextFragment pageFrag : pageKeyFragments) {
                if (processed.contains(pageFrag)) {
                    continue;
                }
                FoundPageNumber fpn = buildFoundPageNumber(pageFrag, processed);
                if (fpn != null) {
                    pageNumbers.add(fpn);
                }
            }
        }

        private List<FooterTextFragment> findPageKeyFragments() {
            List<FooterTextFragment> keyFragments = new ArrayList<>();
            for (FooterTextFragment frag : currentPageFragments) {
                if (isPageKeywordOrPattern(frag.text)) {
                    keyFragments.add(frag);
                }
            }
            return keyFragments;
        }

        private static boolean isPageKeywordOrPattern(String text) {
            if (text == null || text.trim().isEmpty()) {
                return false;
            }
            String lower = text.toLowerCase();
            return lower.contains("page") || lower.contains("seite") || lower.contains("pág")
                    || lower.contains("pag.") || PAGE_NUMBER_PATTERN.matcher(text).find();
        }

        /**
         * Tells whether a footer fragment is a piece of a page number laid out in separate cells,
         * such as the number, the separator or the total: those sit further apart than words do.
         */
        private static boolean isPageNumberPart(String text) {
            return text != null && PAGE_NUMBER_PART_PATTERN.matcher(text.trim()).matches();
        }

        private FoundPageNumber buildFoundPageNumber(FooterTextFragment pageFrag, Set<FooterTextFragment> processed) {
            float startX = pageFrag.minX;
            float endX = pageFrag.maxX;
            float maxHeight = pageFrag.height;
            float lineY = pageFrag.yFromBottom;

            processed.add(pageFrag);

            boolean expanded = true;
            while (expanded) {
                expanded = false;
                for (FooterTextFragment other : currentPageFragments) {
                    if (!processed.contains(other) && Math.abs(other.yFromBottom - lineY) <= FOOTER_LINE_TOLERANCE_Y) {
                        float gapTolerance = isPageNumberPart(other.text) ? FOOTER_NUMBER_GAP_TOLERANCE_X : FOOTER_GAP_TOLERANCE_X;
                        if (other.minX <= endX + gapTolerance && other.maxX >= startX - gapTolerance) {
                            startX = Math.min(startX, other.minX);
                            endX = Math.max(endX, other.maxX);
                            maxHeight = Math.max(maxHeight, other.height);
                            processed.add(other);
                            expanded = true;
                        }
                    }
                }
            }

            float totalWidth = endX - startX;
            if (totalWidth <= 0) {
                totalWidth = 30.0f;
            }

            FoundPageNumber fpn = new FoundPageNumber();
            fpn.pageIndex = currentPageIndex;
            fpn.x = startX;
            fpn.y = lineY;
            fpn.width = totalWidth;
            fpn.height = maxHeight > 0 ? maxHeight : 10.0f;
            return fpn;
        }
    }

    public static byte[] assemble(byte[] bodyPdf, List<AnnexSection> sections, HeaderModel header, ComponentHeadingStyle headingStyle, byte[] logoBytes, Map<String, String> properties) throws Exception {
        return assemble(bodyPdf, sections, header, headingStyle, logoBytes, properties, null);
    }

    public static byte[] assemble(byte[] bodyPdf, List<AnnexSection> sections, HeaderModel header, ComponentHeadingStyle headingStyle, byte[] logoBytes, Map<String, String> properties, TableOfContentsModel tocConfig) throws Exception {
        return assemble(bodyPdf, sections, header, headingStyle, logoBytes, properties, tocConfig, null);
    }

    public static byte[] assemble(byte[] bodyPdf, List<AnnexSection> sections, HeaderModel header, ComponentHeadingStyle headingStyle, byte[] logoBytes, Map<String, String> properties, TableOfContentsModel tocConfig, PaginationModel paginationConfig) throws Exception {
        return assemble(bodyPdf, sections, header, headingStyle, logoBytes, properties, tocConfig, paginationConfig, null);
    }

    public static byte[] assemble(byte[] bodyPdf, List<AnnexSection> sections, HeaderModel header, ComponentHeadingStyle headingStyle, byte[] logoBytes, Map<String, String> properties, TableOfContentsModel tocConfig, PaginationModel paginationConfig, Map<String, String> customI18n) throws Exception {
        return assemble(bodyPdf, sections, header, headingStyle, logoBytes, properties, tocConfig, paginationConfig, customI18n, null);
    }

    public static byte[] assemble(byte[] bodyPdf, List<AnnexSection> sections, HeaderModel header, ComponentHeadingStyle headingStyle, byte[] logoBytes, Map<String, String> properties, TableOfContentsModel tocConfig, PaginationModel paginationConfig, Map<String, String> customI18n, PlaceholderStyle placeholderStyle) throws Exception {
        if (logger.isDebugEnabled()) {
            logger.debug("[ReportPdfAggregator] Starting assemble operation. Body PDF length: " + (bodyPdf != null ? bodyPdf.length : 0) + " bytes, sections: " + (sections != null ? sections.size() : 0));
            if (sections != null) {
                for (AnnexSection sec : sections) {
                    logger.debug("  - AnnexSection title: '" + sec.getTitle() + "', resolver: " + sec.getAnnexIdResolver() + ", documents count: " + (sec.getDocuments() != null ? sec.getDocuments().size() : 0));
                    if (sec.getDocuments() != null) {
                        for (AnnexDocument ad : sec.getDocuments()) {
                            logger.debug("    * AnnexDocument component: '" + ad.getComponentName() + "', size: " + (ad.getPdfBytes() != null ? ad.getPdfBytes().length : 0) + " bytes, isBeCPGDoc: " + ad.isBeCPGDoc());
                        }
                    }
                }
            }
        }
        if (bodyPdf == null || bodyPdf.length == 0) {
            throw new IllegalArgumentException("Body PDF is empty");
        }

        try (PDDocument doc = loadPdf(bodyPdf)) {
            int numBodyPages = doc.getNumberOfPages();
            if (logger.isDebugEnabled()) {
                logger.debug("Core body PDF pages count: " + numBodyPages);
            }
            Map<String, Integer> outlineBookmarks = scanOutlineBookmarks(doc);
            if (logger.isDebugEnabled()) {
                logger.debug("Scanned outline bookmarks: " + outlineBookmarks);
            }
            List<TokenLocator.FoundToken> textTokens = new TokenLocator().findTokens(doc);

            List<InsertionPoint> insertions = resolveInsertionPoints(sections, numBodyPages, outlineBookmarks, textTokens);
            List<MergePart> baseParts = buildBaseParts(insertions, numBodyPages, customI18n);
            List<MergePart> parts = buildFinalParts(baseParts, numBodyPages, tocConfig, sections);

            Map<AnnexSection, Integer> sectionToMergedPageMap = new HashMap<>();
            Map<AnnexDocument, Integer> docToMergedPageMap = new HashMap<>();
            Integer tocPageIndex = calculateMergedPageMetrics(parts, sectionToMergedPageMap, docToMergedPageMap);

            generateRealTocIfEnabled(parts, sections, sectionToMergedPageMap, tocConfig, customI18n);

            Map<Integer, Integer> originalToMergedPageMap = new HashMap<>();
            boolean paginationEnabled = paginationConfig != null && paginationConfig.isEnabled();
            HeaderModel stampedHeader = header != null && header.isEnabled() ? header : null;
            byte[] mergedPdfBytes = executeSequentialMerge(parts, bodyPdf, docToMergedPageMap, originalToMergedPageMap, stampedHeader != null, headingStyle != null, paginationEnabled);

            byte[] result = postProcessMergedPdf(mergedPdfBytes, bodyPdf, numBodyPages, sections, sectionToMergedPageMap, docToMergedPageMap, textTokens, outlineBookmarks, stampedHeader, logoBytes, properties, headingStyle, tocConfig, paginationConfig, originalToMergedPageMap, customI18n, placeholderStyle, tocPageIndex);
            if (logger.isDebugEnabled()) {
                logger.debug("[ReportPdfAggregator] Assemble operation completed successfully. Final PDF size: " + result.length + " bytes");
            }
            return result;
        }
    }

    private static Map<String, Integer> scanOutlineBookmarks(PDDocument doc) {
        Map<String, Integer> outlineBookmarks = new HashMap<>();
        if (doc.getDocumentCatalog().getDocumentOutline() != null) {
            traverseOutline(doc.getDocumentCatalog().getDocumentOutline().getFirstChild(), outlineBookmarks, doc);
        }
        return outlineBookmarks;
    }

    private static List<InsertionPoint> resolveInsertionPoints(List<AnnexSection> sections, int numBodyPages, Map<String, Integer> outlineBookmarks, List<TokenLocator.FoundToken> textTokens) throws Exception {
        List<InsertionPoint> insertions = new ArrayList<>();
        for (AnnexSection section : sections) {
            String key = section.getAnnexKey();
            InsertionPoint ins = new InsertionPoint();
            ins.section = section;

            int pageIdx = -1;
            if (key != null && outlineBookmarks.containsKey("becpg.annex." + key)) {
                pageIdx = outlineBookmarks.get("becpg.annex." + key);
            } else if (section.getAnnexIdResolver() != null && outlineBookmarks.containsKey("becpg.annex." + section.getAnnexIdResolver())) {
                pageIdx = outlineBookmarks.get("becpg.annex." + section.getAnnexIdResolver());
            }

            if (pageIdx == -1) {
                pageIdx = numBodyPages - 1;
            }

            ins.bodyPage = pageIdx;
            insertions.add(ins);
            if (logger.isDebugEnabled()) {
                logger.debug("Resolved insertion point for section '" + section.getTitle() + "' (resolver: " + section.getAnnexIdResolver() + ") -> body page index: " + pageIdx);
            }
        }
        return insertions;
    }

    /**
     * Splits the body around the insertion points, each annex section, or its placeholder when it
     * has no document, following the body page it is inserted after.
     *
     * @param insertions the insertion points, in report order
     * @param numBodyPages the number of pages of the body
     * @param customI18n the custom labels, used for the default placeholder text
     * @return the parts of the merged document, without the table of contents
     * @throws IOException if a placeholder page cannot be generated
     */
    private static List<MergePart> buildBaseParts(List<InsertionPoint> insertions, int numBodyPages, Map<String, String> customI18n) throws IOException {
        Map<Integer, List<InsertionPoint>> insertionsByPage = new LinkedHashMap<>();
        for (InsertionPoint ins : insertions) {
            insertionsByPage.computeIfAbsent(ins.bodyPage, k -> new ArrayList<>()).add(ins);
        }

        List<MergePart> baseParts = new ArrayList<>();
        int lastBodyPage = 0;

        for (Map.Entry<Integer, List<InsertionPoint>> entry : insertionsByPage.entrySet()) {
            int bodyPage = entry.getKey();
            List<InsertionPoint> pageInsertions = entry.getValue();

            if (bodyPage >= lastBodyPage) {
                MergePart partBody = new MergePart();
                partBody.isBody = true;
                partBody.bodyStart = lastBodyPage;
                partBody.bodyEnd = bodyPage;
                baseParts.add(partBody);

                for (InsertionPoint ins : pageInsertions) {
                    MergePart partAnnex = new MergePart();
                    partAnnex.isBody = false;
                    partAnnex.section = ins.section;
                    if (ins.section.getDocuments() == null || ins.section.getDocuments().isEmpty()) {
                        String phText = ins.section.getEmptyPlaceholder();
                        if (phText == null || phText.trim().isEmpty()) {
                            phText = resolveI18nKey(DEFAULT_PLACEHOLDER_KEY, customI18n);
                            if (DEFAULT_PLACEHOLDER_KEY.equals(phText)) {
                                phText = DEFAULT_PLACEHOLDER_TEXT;
                            }
                        }
                        partAnnex.generatedPlaceholder = generatePlaceholderPdf(phText);
                    }
                    baseParts.add(partAnnex);
                }
                lastBodyPage = bodyPage + 1;
            }
        }

        if (lastBodyPage < numBodyPages) {
            MergePart partBody = new MergePart();
            partBody.isBody = true;
            partBody.bodyStart = lastBodyPage;
            partBody.bodyEnd = numBodyPages - 1;
            baseParts.add(partBody);
        }
        return baseParts;
    }

    private static List<MergePart> buildFinalParts(List<MergePart> baseParts, int numBodyPages, TableOfContentsModel tocConfig, List<AnnexSection> sections) throws Exception {
        List<MergePart> parts = new ArrayList<>();
        boolean tocEnabled = tocConfig != null && tocConfig.isEnabled();
        MergePart partTocPlaceholder = null;

        if (tocEnabled) {
            partTocPlaceholder = new MergePart();
            partTocPlaceholder.isBody = false;
            partTocPlaceholder.section = null;
            partTocPlaceholder.generatedPlaceholder = generatePlaceholderPdf("TABLE OF CONTENTS PLACEHOLDER");
        }

        if (!tocEnabled) {
            parts.addAll(baseParts);
        } else {
            int tocPos = tocConfig != null ? tocConfig.getPosition() : 0;
            if (tocPos <= 0) {
                parts.add(partTocPlaceholder);
                parts.addAll(baseParts);
            } else if (tocPos == 1) {
                for (MergePart part : baseParts) {
                    parts.add(part);
                    if (part.isBody && part.bodyEnd == numBodyPages - 1) {
                        parts.add(partTocPlaceholder);
                    }
                }
                if (!parts.contains(partTocPlaceholder)) {
                    parts.add(partTocPlaceholder);
                }
            } else {
                int targetSecIdx = tocPos - 2;
                AnnexSection targetSection = (targetSecIdx >= 0 && targetSecIdx < sections.size()) ? sections.get(targetSecIdx) : null;
                if (targetSection != null) {
                    for (MergePart part : baseParts) {
                        parts.add(part);
                        if (part.section == targetSection) {
                            parts.add(partTocPlaceholder);
                        }
                    }
                } else {
                    parts.addAll(baseParts);
                    parts.add(partTocPlaceholder);
                }
            }
        }
        return parts;
    }

    private static Integer calculateMergedPageMetrics(List<MergePart> parts, Map<AnnexSection, Integer> sectionToMergedPageMap, Map<AnnexDocument, Integer> docToMergedPageMap) throws Exception {
        int runningPageCount = 0;
        Integer tocPageIndex = null;
        for (MergePart part : parts) {
            if (part.isBody) {
                runningPageCount += (part.bodyEnd - part.bodyStart) + 1;
            } else {
                if (part.section != null) {
                    sectionToMergedPageMap.put(part.section, runningPageCount);
                } else {
                    tocPageIndex = runningPageCount;
                }
                if (part.generatedPlaceholder != null) {
                    runningPageCount += 1;
                } else {
                    for (AnnexDocument ad : part.section.getDocuments()) {
                        if (ad.getPdfBytes() != null && ad.getPdfBytes().length > 0) {
                            int pages = ad.getPageCount();
                            if (pages > 0) {
                                docToMergedPageMap.put(ad, runningPageCount);
                                runningPageCount += pages;
                            }
                        }
                    }
                }
            }
        }
        return tocPageIndex;
    }

    private static void generateRealTocIfEnabled(List<MergePart> parts, List<AnnexSection> sections, Map<AnnexSection, Integer> sectionToMergedPageMap, TableOfContentsModel tocConfig, Map<String, String> customI18n) throws Exception {
        boolean tocEnabled = tocConfig != null && tocConfig.isEnabled();
        if (tocEnabled) {
            MergePart partTocPlaceholder = null;
            for (MergePart part : parts) {
                if (!part.isBody && part.section == null) {
                    partTocPlaceholder = part;
                    break;
                }
            }
            if (partTocPlaceholder != null) {
                partTocPlaceholder.generatedPlaceholder = generateDynamicTocPage(sections, sectionToMergedPageMap, tocConfig, customI18n);
            }
        }
    }

    /**
     * Appends the parts one after the other and records where each body page and annex document
     * lands in the merged document. External annex documents are shrunk to keep the header, the
     * component heading and the footer clear when these are stamped.
     *
     * @param parts the parts of the merged document, in order
     * @param bodyPdf the body of the report
     * @param docToMergedPageMap filled with the merged index of the first page of each annex document
     * @param originalToMergedPageMap filled with the merged index of each body page
     * @param headerStamped whether the running header is stamped
     * @param headingsStamped whether the component headings are stamped
     * @param paginationStamped whether the pagination footer is stamped
     * @return the merged document
     * @throws IOException if a part cannot be read or the merged document cannot be written
     */
    private static byte[] executeSequentialMerge(List<MergePart> parts, byte[] bodyPdf, Map<AnnexDocument, Integer> docToMergedPageMap, Map<Integer, Integer> originalToMergedPageMap, boolean headerStamped, boolean headingsStamped, boolean paginationStamped) throws IOException {
        PDFMergerUtility merger = new PDFMergerUtility();
        PDDocument finalDocMerged = new PDDocument();
        List<PDDocument> docsToClose = new ArrayList<>();
        byte[] mergedPdfBytes;
        int mergedPageCount = 0;

        try {
            for (MergePart part : parts) {
                if (part.isBody) {
                    byte[] bodyPartBytes = getPagesSegment(bodyPdf, part.bodyStart, part.bodyEnd);
                    PDDocument segmentDoc = loadPdf(bodyPartBytes);
                    docsToClose.add(segmentDoc);
                    merger.appendDocument(finalDocMerged, segmentDoc);

                    for (int p = part.bodyStart; p <= part.bodyEnd; p++) {
                        originalToMergedPageMap.put(p, mergedPageCount);
                        if (logger.isDebugEnabled()) {
                            logger.debug("[ReportPdfAggregator] Map body page: original index " + p + " -> merged index " + mergedPageCount);
                        }
                        mergedPageCount++;
                    }
                } else {
                    if (part.generatedPlaceholder != null) {
                        PDDocument phDoc = loadPdf(part.generatedPlaceholder);
                        docsToClose.add(phDoc);
                        merger.appendDocument(finalDocMerged, phDoc);
                        mergedPageCount++;
                    } else {
                        for (AnnexDocument ad : part.section.getDocuments()) {
                            if (ad.getPdfBytes() != null && ad.getPdfBytes().length > 0) {
                                PDDocument adDoc = loadDocumentOrConvertImage(ad.getPdfBytes());
                                if (adDoc != null) {
                                    if (logger.isDebugEnabled()) {
                                        logger.debug("[ReportPdfAggregator] Appending component doc '" + ad.getComponentName() + "' starting on merged index " + mergedPageCount + "...");
                                    }
                                    docsToClose.add(adDoc);
                                    if (!ad.isBeCPGDoc()) {
                                        float topReserve = topReserve(headerStamped, headingsStamped && part.section.isComponentHeading());
                                        float bottomReserve = paginationStamped ? AnnexPageFitter.FOOTER_HEIGHT : 0f;
                                        if (topReserve > 0 || bottomReserve > 0) {
                                            try {
                                                adDoc = AnnexPageFitter.fit(adDoc, topReserve, bottomReserve);
                                                docsToClose.add(adDoc);
                                            } catch (IOException | RuntimeException e) {
                                                logger.warn("[ReportPdfAggregator] Could not fit the document of component '" + ad.getComponentName() + "' below the header, it is inserted as it is: " + e.getMessage());
                                            }
                                        }
                                    }
                                    merger.appendDocument(finalDocMerged, adDoc);
                                    docToMergedPageMap.put(ad, mergedPageCount);
                                    mergedPageCount += adDoc.getNumberOfPages();
                                } else {
                                    logger.warn("[ReportPdfAggregator] Skipping unparseable document for component '" + ad.getComponentName() + "'");
                                }
                            }
                        }
                    }
                }
            }
            ByteArrayOutputStream mergedOutputStream = new ByteArrayOutputStream();
            finalDocMerged.save(mergedOutputStream);
            mergedPdfBytes = mergedOutputStream.toByteArray();
        } finally {
            finalDocMerged.close();
            for (PDDocument d : docsToClose) {
                try { d.close(); } catch (Exception e) {}
            }
        }
        return mergedPdfBytes;
    }

    /**
     * Gives the height to keep free at the top of the pages of an external annex document.
     *
     * @param headerStamped whether the running header is stamped
     * @param headingStamped whether the component heading is stamped on the document
     * @return the height to reserve, in points
     */
    private static float topReserve(boolean headerStamped, boolean headingStamped) {
        if (headingStamped) {
            return AnnexPageFitter.COMPONENT_HEADING_HEIGHT;
        }
        return headerStamped ? AnnexPageFitter.HEADER_HEIGHT : 0f;
    }

    private static byte[] postProcessMergedPdf(byte[] mergedPdfBytes, byte[] bodyPdf, int numBodyPages, List<AnnexSection> sections, Map<AnnexSection, Integer> sectionToMergedPageMap, Map<AnnexDocument, Integer> docToMergedPageMap, List<TokenLocator.FoundToken> textTokens, Map<String, Integer> outlineBookmarks, HeaderModel header, byte[] logoBytes, Map<String, String> properties, ComponentHeadingStyle headingStyle, TableOfContentsModel tocConfig, PaginationModel paginationConfig, Map<Integer, Integer> originalToMergedPageMap, Map<String, String> customI18n, PlaceholderStyle placeholderStyle, Integer tocPageIndex) throws Exception {
        boolean tocEnabled = tocConfig != null && tocConfig.isEnabled();
        boolean paginationEnabled = paginationConfig != null && paginationConfig.isEnabled();

        try (PDDocument finalDoc = loadPdf(mergedPdfBytes)) {
            List<PageNumberLocator.FoundPageNumber> oldPageNumbers = paginationEnabled
                    ? locateOldPageNumbers(bodyPdf, originalToMergedPageMap, sections, docToMergedPageMap)
                    : Collections.emptyList();
            eraseReplacedText(finalDoc, textTokens, originalToMergedPageMap, oldPageNumbers);

            if (headingStyle != null) {
                stampComponentHeadings(finalDoc, sections, docToMergedPageMap, headingStyle);
            }

            rewriteToCPageNumbers(finalDoc, textTokens, sections, sectionToMergedPageMap, outlineBookmarks, originalToMergedPageMap, placeholderStyle);

            if (paginationEnabled) {
                coverOldPageNumbers(finalDoc, oldPageNumbers);
            }

            if (tocEnabled) {
                addClickableToCLinks(finalDoc, sections, sectionToMergedPageMap, tocPageIndex);
            }

            if (header != null || paginationEnabled) {
                stampRunningHeadersFooters(finalDoc, header, logoBytes, properties, originalToMergedPageMap, sections, docToMergedPageMap, tocPageIndex, paginationConfig, paginationEnabled, customI18n);
            }

            ByteArrayOutputStream finalOut = new ByteArrayOutputStream();
            finalDoc.save(finalOut);
            return finalOut.toByteArray();
        }
    }

    private static void stampComponentHeadings(PDDocument finalDoc, List<AnnexSection> sections, Map<AnnexDocument, Integer> docToMergedPageMap, ComponentHeadingStyle headingStyle) throws IOException {
        for (AnnexSection section : sections) {
            if (section.isComponentHeading() && section.getDocuments() != null) {
                for (AnnexDocument ad : section.getDocuments()) {
                    Integer pIdx = docToMergedPageMap.get(ad);
                    if (pIdx != null && !ad.isBeCPGDoc()) {
                        stampComponentHeading(finalDoc, pIdx, ad.getComponentName(), headingStyle);
                    }
                }
            }
        }
    }

    /**
     * Picks, among the sections sharing a key, the one the n-th page placeholder of that key points
     * to. Sections that carry their rank are matched on it, an annex left out of the report then
     * having no target; the others follow the order of the sections. A placeholder repeated beyond
     * the last annex of the key points to that last annex.
     *
     * @param matchingSections the sections sharing the key, in report order, not empty
     * @param occurrence the zero-based rank of the placeholder among those of the key
     * @return the section the placeholder points to, or null when its annex is not in the report
     */
    private static AnnexSection findSectionForOccurrence(List<AnnexSection> matchingSections, int occurrence) {
        AnnexSection lastRanked = null;
        for (AnnexSection section : matchingSections) {
            if (section.getKeyOccurrence() == occurrence) {
                return section;
            }
            if (section.getKeyOccurrence() >= 0 && (lastRanked == null || section.getKeyOccurrence() > lastRanked.getKeyOccurrence())) {
                lastRanked = section;
            }
        }
        if (lastRanked != null) {
            return occurrence > lastRanked.getKeyOccurrence() ? lastRanked : null;
        }
        return matchingSections.get(Math.min(occurrence, matchingSections.size() - 1));
    }

    private static void rewriteToCPageNumbers(PDDocument finalDoc, List<TokenLocator.FoundToken> textTokens, List<AnnexSection> sections, Map<AnnexSection, Integer> sectionToMergedPageMap, Map<String, Integer> outlineBookmarks, Map<Integer, Integer> originalToMergedPageMap, PlaceholderStyle placeholderStyle) throws IOException {
        List<TokenLocator.FoundToken> orderedTokens = new ArrayList<>(textTokens);
        orderedTokens.sort(Comparator.<TokenLocator.FoundToken>comparingInt(ft -> ft.pageIndex).thenComparingDouble(ft -> ft.y).thenComparingDouble(ft -> ft.x));
        Map<String, Integer> occurrencesByKey = new HashMap<>();

        for (TokenLocator.FoundToken ft : orderedTokens) {
            if (ft.token.startsWith("{{page:")) {
                String rk = ft.token.substring(7, ft.token.length() - 2).trim();
                Integer targetMergedPage = null;

                List<AnnexSection> matchingSections = new ArrayList<>();
                for (AnnexSection section : sections) {
                    String annexKey = section.getAnnexKey();
                    if ((annexKey != null && annexKey.equalsIgnoreCase(rk))
                            || (section.getAnnexIdResolver() != null && section.getAnnexIdResolver().equalsIgnoreCase(rk))) {
                        matchingSections.add(section);
                    }
                }
                if (!matchingSections.isEmpty()) {
                    String countedKey = String.valueOf(matchingSections.get(0).getAnnexKey()).toLowerCase();
                    int occurrence = occurrencesByKey.merge(countedKey, 1, Integer::sum) - 1;
                    AnnexSection target = findSectionForOccurrence(matchingSections, occurrence);
                    if (target != null) {
                        targetMergedPage = sectionToMergedPageMap.get(target);
                    }
                }

                if (targetMergedPage == null && outlineBookmarks.containsKey("becpg.tocsec." + rk)) {
                    int originalSecPage = outlineBookmarks.get("becpg.tocsec." + rk);
                    targetMergedPage = originalToMergedPageMap.get(originalSecPage);
                }

                int mergedEntryPageIdx = originalToMergedPageMap.getOrDefault(ft.pageIndex, ft.pageIndex);
                if (mergedEntryPageIdx < finalDoc.getNumberOfPages()) {
                    if (targetMergedPage != null) {
                        overwriteTokenWithPageNumber(finalDoc, mergedEntryPageIdx, ft, targetMergedPage + 1, targetMergedPage, placeholderStyle);
                    } else {
                        overwriteTokenWithText(finalDoc, mergedEntryPageIdx, ft, "N/A", placeholderStyle);
                    }
                }
            }
        }
    }

    /**
     * Locates the page numbers written by the report engine on the body pages and on the beCPG
     * documents annexed, at their position in the merged document.
     */
    private static List<PageNumberLocator.FoundPageNumber> locateOldPageNumbers(byte[] bodyPdf, Map<Integer, Integer> originalToMergedPageMap, List<AnnexSection> sections, Map<AnnexDocument, Integer> docToMergedPageMap) throws IOException {
        List<PageNumberLocator.FoundPageNumber> birtPageNums = new ArrayList<>();
        try (PDDocument originalBodyDoc = loadPdf(bodyPdf)) {
            PageNumberLocator pageNumLocator = new PageNumberLocator();
            birtPageNums.addAll(pageNumLocator.locatePageNumbers(originalBodyDoc));
        }

        for (PageNumberLocator.FoundPageNumber fpn : birtPageNums) {
            Integer mappedIdx = originalToMergedPageMap.get(fpn.pageIndex);
            if (mappedIdx != null) {
                fpn.pageIndex = mappedIdx;
            }
        }

        for (AnnexSection section : sections) {
            if (section.getDocuments() != null) {
                for (AnnexDocument ad : section.getDocuments()) {
                    if (ad.isBeCPGDoc()) {
                        Integer startPageIdx = docToMergedPageMap.get(ad);
                        if (startPageIdx != null) {
                            for (PageNumberLocator.FoundPageNumber fpn : ad.getLocatedPageNumbers()) {
                                PageNumberLocator.FoundPageNumber mappedFpn = new PageNumberLocator.FoundPageNumber();
                                mappedFpn.pageIndex = startPageIdx + fpn.pageIndex;
                                mappedFpn.x = fpn.x;
                                mappedFpn.y = fpn.y;
                                mappedFpn.width = fpn.width;
                                mappedFpn.height = fpn.height;
                                birtPageNums.add(mappedFpn);
                            }
                        }
                    }
                }
            }
        }

        return birtPageNums;
    }

    /**
     * Removes from the page content the text the aggregator replaces: the table of contents
     * placeholders and the page numbers of the report engine. A page that cannot be rewritten is
     * left as it is, the text being masked afterwards.
     */
    private static void eraseReplacedText(PDDocument finalDoc, List<TokenLocator.FoundToken> textTokens, Map<Integer, Integer> originalToMergedPageMap, List<PageNumberLocator.FoundPageNumber> oldPageNumbers) throws IOException {
        Map<Integer, List<PdfTextEraser.Region>> regionsByPage = new HashMap<>();
        for (TokenLocator.FoundToken ft : textTokens) {
            int pageIndex = originalToMergedPageMap.getOrDefault(ft.pageIndex, ft.pageIndex);
            regionsByPage.computeIfAbsent(pageIndex, k -> new ArrayList<>()).add(new PdfTextEraser.Region(ft.x, ft.x + ft.width, ft.y, TOKEN_LINE_TOLERANCE_Y));
        }
        for (PageNumberLocator.FoundPageNumber fpn : oldPageNumbers) {
            if (fpn.pageIndex >= 0 && fpn.pageIndex < finalDoc.getNumberOfPages() && fpn.y <= PageNumberLocator.MAX_FOOTER_Y) {
                float pageHeight = finalDoc.getPage(fpn.pageIndex).getMediaBox().getHeight();
                regionsByPage.computeIfAbsent(fpn.pageIndex, k -> new ArrayList<>()).add(new PdfTextEraser.Region(fpn.x, fpn.x + fpn.width, pageHeight - fpn.y, PageNumberLocator.FOOTER_LINE_TOLERANCE_Y));
            }
        }

        PdfTextEraser eraser = new PdfTextEraser();
        for (Map.Entry<Integer, List<PdfTextEraser.Region>> entry : regionsByPage.entrySet()) {
            int pageIndex = entry.getKey();
            if (pageIndex < 0 || pageIndex >= finalDoc.getNumberOfPages()) {
                continue;
            }
            try {
                eraser.erase(finalDoc, pageIndex, entry.getValue());
            } catch (IOException | RuntimeException e) {
                logger.warn("Could not remove the replaced text from page " + (pageIndex + 1) + ", it stays masked only: " + e.getMessage());
            }
        }
    }

    /**
     * Masks the page numbers of the report engine with a white rectangle.
     *
     * @param finalDoc the merged document
     * @param birtPageNums the page numbers located in the merged document
     * @throws IOException if a page cannot be written
     */
    private static void coverOldPageNumbers(PDDocument finalDoc, List<PageNumberLocator.FoundPageNumber> birtPageNums) throws IOException {
        for (PageNumberLocator.FoundPageNumber fpn : birtPageNums) {
            if (fpn.pageIndex >= 0 && fpn.pageIndex < finalDoc.getNumberOfPages() && fpn.y <= PageNumberLocator.MAX_FOOTER_Y) {
                PDPage page = finalDoc.getPage(fpn.pageIndex);
                float pdfY = fpn.y;
                try (PDPageContentStream canvas = new PDPageContentStream(finalDoc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                    canvas.setNonStrokingColor(Color.WHITE);
                    float padX = PageNumberLocator.DEFAULT_MASK_PADDING;
                    float padY = PageNumberLocator.DEFAULT_MASK_PADDING;
                    float rectWidth = Math.max(fpn.width + (padX * 2), 60.0f);
                    canvas.addRect(fpn.x - padX, pdfY - padY, rectWidth, Math.max(fpn.height, 10.0f) + (padY * 2));
                    canvas.fill();
                }
            }
        }
    }

    private static void addClickableToCLinks(PDDocument finalDoc, List<AnnexSection> sections, Map<AnnexSection, Integer> sectionToMergedPageMap, Integer tocPageIndex) throws IOException {
        if (tocPageIndex == null || tocPageIndex < 0 || tocPageIndex >= finalDoc.getNumberOfPages()) {
            return;
        }
        PDPage tocPage = finalDoc.getPage(tocPageIndex);
        float y = tocPage.getMediaBox().getHeight() - 130;
        for (AnnexSection sec : sections) {
            Integer targetMergedPage = sectionToMergedPageMap.get(sec);
            if (targetMergedPage != null && targetMergedPage >= 0 && targetMergedPage < finalDoc.getNumberOfPages()) {
                PDAnnotationLink link = new PDAnnotationLink();
                PDBorderStyleDictionary border = new PDBorderStyleDictionary();
                border.setWidth(0);
                link.setBorderStyle(border);

                PDRectangle rect = new PDRectangle();
                rect.setLowerLeftX(50);
                rect.setLowerLeftY(y - 5);
                rect.setUpperRightX(tocPage.getMediaBox().getWidth() - 50);
                rect.setUpperRightY(y + 12);
                link.setRectangle(rect);

                PDActionGoTo action = new PDActionGoTo();
                PDPageDestination dest = new PDPageFitWidthDestination();
                dest.setPage(finalDoc.getPage(targetMergedPage));
                action.setDestination(dest);
                link.setAction(action);

                tocPage.getAnnotations().add(link);
                y -= 25;
            }
        }
    }

    private static void stampRunningHeadersFooters(PDDocument finalDoc, HeaderModel header, byte[] logoBytes, Map<String, String> properties, Map<Integer, Integer> originalToMergedPageMap, List<AnnexSection> sections, Map<AnnexDocument, Integer> docToMergedPageMap, Integer tocPageIndex, PaginationModel paginationConfig, boolean paginationEnabled, Map<String, String> customI18n) throws IOException {
        Set<Integer> noHeaderPageIndexes = new HashSet<>(originalToMergedPageMap.values());
        if (tocPageIndex != null) {
            noHeaderPageIndexes.add(tocPageIndex);
        }
        for (AnnexSection section : sections) {
            if (section.getDocuments() != null) {
                for (AnnexDocument ad : section.getDocuments()) {
                    if (ad.isBeCPGDoc()) {
                        Integer startPageIdx = docToMergedPageMap.get(ad);
                        if (startPageIdx != null) {
                            int pages = ad.getPageCount();
                            for (int p = startPageIdx; p < startPageIdx + pages; p++) {
                                noHeaderPageIndexes.add(p);
                            }
                        }
                    }
                }
            }
        }
        stampHeaderFooter(finalDoc, header, logoBytes, properties, noHeaderPageIndexes, paginationConfig, paginationEnabled, customI18n);
    }

    private static void traverseOutline(PDOutlineItem item, Map<String, Integer> bookmarkPages, PDDocument document) {
        if (item == null) return;
        String title = item.getTitle();
        if (title != null) {
            try {
                int pageNum = resolvePageNum(item, document);
                if (pageNum != -1) {
                    bookmarkPages.put(title, pageNum);
                }
            } catch (Exception e) {
                logger.error("Error resolving outline page number: " + e.getMessage(), e);
            }
        }
        traverseOutline(item.getFirstChild(), bookmarkPages, document);
        traverseOutline(item.getNextSibling(), bookmarkPages, document);
    }

    private static int resolvePageNum(PDOutlineItem item, PDDocument doc) throws IOException {
        if (item.getDestination() != null) {
            return findPageNum(item.getDestination(), doc);
        } else if (item.getAction() instanceof PDActionGoTo) {
            PDActionGoTo action = (PDActionGoTo) item.getAction();
            return findPageNum(action.getDestination(), doc);
        }
        return -1;
    }

    private static int findPageNum(org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDDestination dest, PDDocument doc) throws IOException {
        if (dest instanceof PDPageDestination) {
            PDPageDestination pageDest = (PDPageDestination) dest;
            PDPage page = pageDest.getPage();
            if (page != null) {
                return doc.getPages().indexOf(page);
            }
            return pageDest.getPageNumber();
        }
        return -1;
    }

    private static byte[] getPagesSegment(byte[] pdf, int startPage0, int endPage0) throws IOException {
        try (PDDocument source = loadPdf(pdf); PDDocument target = new PDDocument()) {
            for (int i = startPage0; i <= endPage0; i++) {
                target.importPage(source.getPage(i));
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            target.save(out);
            return out.toByteArray();
        }
    }

    public static String resolveI18nKey(String key, Map<String, String> customI18n) {
        if (key == null || key.trim().isEmpty()) {
            return key;
        }
        if (customI18n != null && customI18n.containsKey(key)) {
            String val = customI18n.get(key);
            if (val != null && !val.trim().isEmpty()) {
                return val;
            }
        }
        try {
            String msg = MessageHelper.getMessage(key);
            if (msg != null && !msg.trim().isEmpty()) {
                return msg;
            }
        } catch (Exception e) {
            // Fallback to key
        }
        return key;
    }

    private static String sanitizeTextForFont(String text, PDFont font) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            try {
                font.encode(String.valueOf(c));
                sb.append(c);
            } catch (Exception e) {
                sb.append('?');
            }
        }
        return sb.toString();
    }

    private static byte[] generatePlaceholderPdf(String text) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            try (PDPageContentStream canvas = new PDPageContentStream(doc, page)) {
                canvas.beginText();
                PDType1Font font = resolveFont(DEFAULT_FONT_ARIAL_BOLD, true);
                canvas.setFont(font, 12);
                canvas.setNonStrokingColor(Color.DARK_GRAY);
                canvas.newLineAtOffset(100, 500);
                canvas.showText(sanitizeTextForFont(text, font));
                canvas.endText();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static void stampComponentHeading(PDDocument doc, int pageIndex, String componentName, ComponentHeadingStyle style) throws IOException {
        PDPage page = doc.getPage(pageIndex);
        PDRectangle mediaBox = page.getMediaBox();
        float x0 = mediaBox.getLowerLeftX();
        float y0 = mediaBox.getLowerLeftY();
        float height = mediaBox.getHeight();
        try (PDPageContentStream canvas = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
            canvas.beginText();
            Color color = parseColor(style.getColor(), COLOR_PRIMARY);
            canvas.setNonStrokingColor(color);
            PDType1Font font = resolveFont(style.getFont(), true);
            canvas.setFont(font, style.getSize() != null ? style.getSize() : 11);
            canvas.newLineAtOffset(x0 + 50, y0 + height - 85);
            String text = (style.getPrefix() != null ? style.getPrefix() : "") + componentName.toUpperCase();
            canvas.showText(sanitizeTextForFont(text, font));
            canvas.endText();
        }
    }

    private static void overwriteTokenWithPageNumber(PDDocument doc, int entryPageIndex, TokenLocator.FoundToken ft, int resolvedPageNumber, int targetPageIndex, PlaceholderStyle placeholderStyle) throws IOException {
        if (entryPageIndex < 0 || entryPageIndex >= doc.getNumberOfPages()) {
            return;
        }
        PDPage page = doc.getPage(entryPageIndex);
        PDRectangle mediaBox = page.getMediaBox();
        float x0 = mediaBox.getLowerLeftX();
        float y0 = mediaBox.getLowerLeftY();
        float pdfY = y0 + mediaBox.getHeight() - ft.y;
        try (PDPageContentStream canvas = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
            canvas.setNonStrokingColor(Color.WHITE);
            float padX = PageNumberLocator.DEFAULT_MASK_PADDING;
            float padY = 4.0f;
            canvas.addRect(x0 + ft.x - padX, pdfY - padY, ft.width + (padX * 2), Math.max(ft.height, 10.0f) + (padY * 2));
            canvas.fill();

            String pageStr = String.valueOf(resolvedPageNumber);
            PDType1Font font = resolveFont(placeholderStyle != null ? placeholderStyle.getFont() : DEFAULT_FONT_ARIAL_BOLD, true);
            float fontSize = (placeholderStyle != null && placeholderStyle.getSize() != null) ? placeholderStyle.getSize().floatValue() : 9.0f;
            float strWidth = font.getStringWidth(pageStr) / 1000.0f * fontSize;
            float drawX = ft.x + ft.width - strWidth;

            String colorHex = (placeholderStyle != null && placeholderStyle.getColor() != null) ? placeholderStyle.getColor() : DEFAULT_COLOR_BLACK;
            canvas.beginText();
            canvas.setNonStrokingColor(parseColor(colorHex, COLOR_BLACK));
            canvas.setFont(font, fontSize);
            canvas.newLineAtOffset(x0 + drawX, pdfY);
            canvas.showText(pageStr);
            canvas.endText();

            if (targetPageIndex >= 0 && targetPageIndex < doc.getNumberOfPages()) {
                PDAnnotationLink link = new PDAnnotationLink();
                PDBorderStyleDictionary border = new PDBorderStyleDictionary();
                border.setWidth(0);
                link.setBorderStyle(border);

                PDRectangle rect = new PDRectangle();
                rect.setLowerLeftX(x0 + drawX - 2);
                rect.setLowerLeftY(pdfY - 2);
                rect.setUpperRightX(x0 + drawX + strWidth + 2);
                rect.setUpperRightY(pdfY + Math.max(ft.height, 10.0f) + 2);
                link.setRectangle(rect);

                PDActionGoTo action = new PDActionGoTo();
                PDPageDestination dest = new PDPageFitWidthDestination();
                dest.setPage(doc.getPage(targetPageIndex));
                action.setDestination(dest);
                link.setAction(action);

                page.getAnnotations().add(link);
            }
        }
    }

    private static void overwriteTokenWithText(PDDocument doc, int entryPageIndex, TokenLocator.FoundToken ft, String text, PlaceholderStyle placeholderStyle) throws IOException {
        if (entryPageIndex < 0 || entryPageIndex >= doc.getNumberOfPages()) {
            return;
        }
        PDPage page = doc.getPage(entryPageIndex);
        PDRectangle mediaBox = page.getMediaBox();
        float x0 = mediaBox.getLowerLeftX();
        float y0 = mediaBox.getLowerLeftY();
        float pdfY = y0 + mediaBox.getHeight() - ft.y;
        try (PDPageContentStream canvas = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
            canvas.setNonStrokingColor(Color.WHITE);
            float padX = PageNumberLocator.DEFAULT_MASK_PADDING;
            float padY = 4.0f;
            canvas.addRect(x0 + ft.x - padX, pdfY - padY, ft.width + (padX * 2), Math.max(ft.height, 10.0f) + (padY * 2));
            canvas.fill();

            PDType1Font font = resolveFont(placeholderStyle != null ? placeholderStyle.getFont() : DEFAULT_FONT_ARIAL, false);
            float fontSize = (placeholderStyle != null && placeholderStyle.getSize() != null) ? placeholderStyle.getSize().floatValue() : 8.5f;
            String sanitizedText = sanitizeTextForFont(text, font);
            float strWidth = font.getStringWidth(sanitizedText) / 1000.0f * fontSize;
            float drawX = ft.x + ft.width - strWidth;

            String colorHex = (placeholderStyle != null && placeholderStyle.getColor() != null) ? placeholderStyle.getColor() : DEFAULT_COLOR_MUTED;
            canvas.beginText();
            canvas.setNonStrokingColor(parseColor(colorHex, COLOR_MUTED));
            canvas.setFont(font, fontSize);
            canvas.newLineAtOffset(x0 + drawX, pdfY + 1);
            canvas.showText(sanitizedText);
            canvas.endText();
        }
    }

    private static PDDocument loadDocumentOrConvertImage(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        try {
            return loadPdf(bytes);
        } catch (Exception e) {
            return convertImageToPdfDocument(bytes);
        }
    }

    private static PDDocument convertImageToPdfDocument(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        PDDocument doc = new PDDocument();
        try {
            PDImageXObject image = PDImageXObject.createFromByteArray(doc, bytes, "annex-image");
            if (image.getWidth() <= 0 || image.getHeight() <= 0) {
                doc.close();
                logger.warn("Image has invalid dimensions: " + image.getWidth() + "x" + image.getHeight());
                return null;
            }
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            float pageWidth = page.getMediaBox().getWidth();
            float pageHeight = page.getMediaBox().getHeight();
            float margin = 40;
            float scale = Math.min((pageWidth - 2 * margin) / image.getWidth(), (pageHeight - 2 * margin) / image.getHeight());
            if (scale > 1.0f) {
                scale = 1.0f;
            }

            float drawWidth = image.getWidth() * scale;
            float drawHeight = image.getHeight() * scale;
            try (PDPageContentStream canvas = new PDPageContentStream(doc, page)) {
                canvas.drawImage(image, (pageWidth - drawWidth) / 2, (pageHeight - drawHeight) / 2, drawWidth, drawHeight);
            }
            return doc;
        } catch (Exception ex) {
            try {
                doc.close();
            } catch (Exception e) {
                // ignore
            }
            logger.warn("Failed to load annex file as PDF or convert as image, skipping file: " + ex.getMessage());
            return null;
        }
    }

    private static void stampHeaderFooter(PDDocument doc, HeaderModel header, byte[] logoBytes, Map<String, String> properties, Collection<Integer> bodyPageIndexes, PaginationModel paginationConfig, boolean paginationEnabled, Map<String, String> customI18n) throws IOException {
        PDImageXObject logoImg = null;
        if (logoBytes != null && logoBytes.length > 0) {
            try {
                logoImg = PDImageXObject.createFromByteArray(doc, logoBytes, "logo");
            } catch (Exception e) {
                logger.error("Failed to parse logo bytes for overlay", e);
            }
        }

        int totalPages = doc.getNumberOfPages();
        int startPage = 1;
        if (paginationConfig != null && paginationConfig.getStartNumberingAt() != null) {
            startPage = paginationConfig.getStartNumberingAt();
        } else if (header != null && header.getStartNumberingAt() != null) {
            startPage = header.getStartNumberingAt();
        }

        String title = header != null ? resolveI18nKey(resolvePlaceholders(header.getTitle(), properties), customI18n) : "";
        String subtitle = header != null ? resolveI18nKey(resolvePlaceholders(header.getSubtitle(), properties), customI18n) : "";
        String dateStr = header != null ? resolvePlaceholders(header.getDate(), properties) : "";

        for (int i = startPage - 1; i < totalPages; i++) {
            PDPage page = doc.getPage(i);
            PDRectangle mediaBox = page.getMediaBox();
            float x0 = mediaBox.getLowerLeftX();
            float y0 = mediaBox.getLowerLeftY();
            float width = mediaBox.getWidth();
            float height = mediaBox.getHeight();

            boolean isBodyPage = bodyPageIndexes != null && bodyPageIndexes.contains(i);

            try (PDPageContentStream canvas = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                if (header != null && !isBodyPage) {
                    canvas.setStrokingColor(Color.LIGHT_GRAY);
                    canvas.setLineWidth(0.5f);
                    canvas.moveTo(x0 + 50, y0 + height - 60);
                    canvas.lineTo(x0 + width - 50, y0 + height - 60);
                    canvas.stroke();

                    canvas.beginText();
                    canvas.setNonStrokingColor(COLOR_PRIMARY);
                    PDType1Font boldFont = resolveFont(DEFAULT_FONT_ARIAL_BOLD, true);
                    canvas.setFont(boldFont, 8);
                    canvas.newLineAtOffset(x0 + 50, y0 + height - 45);
                    canvas.showText(sanitizeTextForFont(title != null ? title : "", boldFont));
                    canvas.endText();

                    PDType1Font regularFont = resolveFont(DEFAULT_FONT_ARIAL, false);
                    if (subtitle != null && !subtitle.isEmpty()) {
                        canvas.beginText();
                        canvas.setNonStrokingColor(Color.DARK_GRAY);
                        canvas.setFont(regularFont, 8);
                        canvas.newLineAtOffset(x0 + 50, y0 + height - 55);
                        canvas.showText(sanitizeTextForFont(subtitle, regularFont));
                        canvas.endText();
                    }

                    if (logoImg != null) {
                        float logoWidth = 60;
                        float logoHeight = 20;
                        canvas.drawImage(logoImg, x0 + width - 50 - logoWidth, y0 + height - 50, logoWidth, logoHeight);
                    } else if (dateStr != null && !dateStr.isEmpty()) {
                        canvas.beginText();
                        canvas.setNonStrokingColor(Color.GRAY);
                        canvas.setFont(regularFont, 8);
                        canvas.newLineAtOffset(x0 + width - 150, y0 + height - 45);
                        canvas.showText(sanitizeTextForFont(dateStr, regularFont));
                        canvas.endText();
                    }
                }

                if (paginationEnabled && isBodyPage) {
                    canvas.setNonStrokingColor(Color.WHITE);
                    canvas.addRect(x0 + width - 160, y0 + 15, 140, 35);
                    canvas.fill();
                }

                if (paginationEnabled) {
                    if (!isBodyPage) {
                        canvas.setStrokingColor(Color.LIGHT_GRAY);
                        canvas.setLineWidth(0.5f);
                        canvas.moveTo(x0 + 50, y0 + 50);
                        canvas.lineTo(x0 + width - 50, y0 + 50);
                        canvas.stroke();
                    }

                    String pageFormat = "Page ${page} / ${total}";
                    if (paginationConfig != null && paginationConfig.getFormat() != null && !paginationConfig.getFormat().isEmpty()) {
                        pageFormat = paginationConfig.getFormat();
                    }
                    String pageText = pageFormat.replace("${page}", String.valueOf(i + 1)).replace("${total}", String.valueOf(totalPages));

                    String pageFontName = (paginationConfig != null && paginationConfig.getFont() != null) ? paginationConfig.getFont() : DEFAULT_FONT_ARIAL;
                    float pageFontSize = (paginationConfig != null && paginationConfig.getSize() != null) ? paginationConfig.getSize().floatValue() : 8.0f;
                    String pageColorHex = (paginationConfig != null && paginationConfig.getColor() != null) ? paginationConfig.getColor() : DEFAULT_COLOR_SECONDARY;

                    canvas.beginText();
                    canvas.setNonStrokingColor(parseColor(pageColorHex, COLOR_SECONDARY));
                    PDType1Font regularFont = resolveFont(pageFontName, false);
                    canvas.setFont(regularFont, pageFontSize);
                    canvas.newLineAtOffset(x0 + width - 120, y0 + 38);
                    canvas.showText(sanitizeTextForFont(pageText, regularFont));
                    canvas.endText();
                }
            }
        }
    }

    private static String resolvePlaceholders(String template, Map<String, String> properties) {
        if (template == null) return "";
        String result = template;
        if (properties != null) {
            for (Map.Entry<String, String> entry : properties.entrySet()) {
                if (entry.getValue() != null) {
                    result = result.replace("${" + entry.getKey() + "}", entry.getValue());
                }
            }
        }
        result = result.replaceAll("\\$\\{[^}]+\\}", "");
        return result.trim();
    }

    private static byte[] generateDynamicTocPage(List<AnnexSection> sections, Map<AnnexSection, Integer> sectionToMergedPageMap, TableOfContentsModel config, Map<String, String> customI18n) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            PDRectangle mediaBox = page.getMediaBox();
            float width = mediaBox.getWidth();
            float height = mediaBox.getHeight();

            try (PDPageContentStream canvas = new PDPageContentStream(doc, page)) {
                canvas.beginText();
                Color titleColor = parseColor(config.getColor(), COLOR_PRIMARY);
                canvas.setNonStrokingColor(titleColor);
                PDType1Font boldFont = resolveFont(config.getFont() != null ? config.getFont() : DEFAULT_FONT_ARIAL_BOLD, true);
                canvas.setFont(boldFont, config.getSize() != null ? config.getSize() : 16);
                canvas.newLineAtOffset(50, height - 80);
                canvas.showText(sanitizeTextForFont(resolveI18nKey(config.getTitle(), customI18n), boldFont));
                canvas.endText();

                canvas.setStrokingColor(Color.LIGHT_GRAY);
                canvas.setLineWidth(1.0f);
                canvas.moveTo(50, height - 95);
                canvas.lineTo(width - 50, height - 95);
                canvas.stroke();

                float y = height - 130;
                PDType1Font regularFont = resolveFont(DEFAULT_FONT_ARIAL, false);
                for (AnnexSection sec : sections) {
                    Integer pageIndex = sectionToMergedPageMap.get(sec);
                    if (pageIndex != null) {
                        int pNum = pageIndex + 1;
                        String sectionTitle = resolveI18nKey(sec.getTitle(), customI18n);
                        String sanitizedTitle = sanitizeTextForFont(sectionTitle, regularFont);
                        canvas.beginText();
                        canvas.setNonStrokingColor(Color.DARK_GRAY);
                        canvas.setFont(regularFont, 10);
                        canvas.newLineAtOffset(50, y);
                        canvas.showText(sanitizedTitle);
                        canvas.endText();

                        canvas.beginText();
                        canvas.newLineAtOffset(width - 70, y);
                        canvas.showText(String.valueOf(pNum));
                        canvas.endText();

                        float titleWidth = regularFont.getStringWidth(sanitizedTitle) / 1000.0f * 10.0f;
                        float lineStartX = Math.min(50 + titleWidth + 10, width - 90);
                        if (lineStartX < width - 90) {
                            canvas.setStrokingColor(Color.LIGHT_GRAY);
                            canvas.setLineWidth(0.5f);
                            canvas.setLineDashPattern(new float[]{1, 3}, 0);
                            canvas.moveTo(lineStartX, y + 2);
                            canvas.lineTo(width - 90, y + 2);
                            canvas.stroke();
                        }
                        y -= 25;
                    }
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }
}