package fr.becpg.repo.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.openxmlformats.schemas.drawingml.x2006.spreadsheetDrawing.STEditAs;

/**
 * Unit tests for {@link ExcelPicture}.
 */
public class ExcelPictureTest {

    private static final int TEMPLATE_COLUMN_WIDTH = 40 * 256;

    private static final String PNG = "png";

    private static final String JPEG = "jpg";

    private static final byte[] UNREADABLE_PICTURE = { 1, 2, 3 };

    private XSSFWorkbook workbook;
    private XSSFSheet sheet;

    @Before
    public void createSheet() {
        workbook = new XSSFWorkbook();
        sheet = workbook.createSheet();
        sheet.setColumnWidth(0, TEMPLATE_COLUMN_WIDTH);
    }

    @After
    public void closeWorkbook() throws IOException {
        workbook.close();
    }

    @Test
    public void keepsTemplateColumnWidth() throws IOException {
        ExcelPicture.addToCell(createCell(), picture(300, 100, PNG));

        assertEquals(TEMPLATE_COLUMN_WIDTH, sheet.getColumnWidth(0));
    }

    @Test
    public void raisesLowRowToMinimumHeight() throws IOException {
        XSSFCell cell = createCell();

        ExcelPicture.addToCell(cell, picture(300, 100, PNG));

        assertEquals(ExcelPicture.MIN_ROW_HEIGHT, cell.getRow().getHeight());
    }

    @Test
    public void keepsHigherRow() throws IOException {
        XSSFCell cell = createCell();
        cell.getRow().setHeight((short) 2000);

        ExcelPicture.addToCell(cell, picture(300, 100, PNG));

        assertEquals(2000, cell.getRow().getHeight());
    }

    @Test
    public void anchorsPictureInItsOwnCell() throws IOException {
        ExcelPicture.addToCell(createCell(), picture(300, 100, PNG));

        XSSFClientAnchor anchor = pictureAnchor();
        assertEquals(anchor.getCol1(), anchor.getCol2());
        assertEquals(anchor.getRow1(), anchor.getRow2());
    }

    @Test
    public void keepsPictureProportions() throws IOException {
        ExcelPicture.addToCell(createCell(), picture(300, 100, PNG));

        XSSFClientAnchor anchor = pictureAnchor();
        double ratio = (double) (anchor.getDx2() - anchor.getDx1()) / (anchor.getDy2() - anchor.getDy1());
        assertEquals(3.0, ratio, 0.05);
    }

    @Test
    public void keepsPictureInsideTheCell() throws IOException {
        XSSFCell cell = createCell();

        ExcelPicture.addToCell(cell, picture(300, 100, PNG));

        XSSFClientAnchor anchor = pictureAnchor();
        assertTrue(anchor.getDx2() <= (columnWidthInEmu() + Units.EMU_PER_PIXEL));
        assertTrue(anchor.getDy2() <= (rowHeightInEmu(cell) + Units.EMU_PER_PIXEL));
    }

    @Test
    public void pictureDoesNotStretchWhenTheRowIsResized() throws IOException {
        ExcelPicture.addToCell(createCell(), picture(300, 100, PNG));

        assertEquals(STEditAs.ONE_CELL, sheet.getDrawingPatriarch().getCTDrawing().getTwoCellAnchorArray(0).getEditAs());
    }

    @Test
    public void unreadablePictureFillsItsCell() {
        XSSFCell cell = createCell();

        ExcelPicture.addToCell(cell, UNREADABLE_PICTURE);

        XSSFClientAnchor anchor = pictureAnchor();
        assertEquals(0, anchor.getDx1());
        assertEquals(0, anchor.getDy1());
        assertEquals(columnWidthInEmu(), anchor.getDx2(), Units.EMU_PER_PIXEL);
        assertEquals(rowHeightInEmu(cell), anchor.getDy2(), Units.EMU_PER_PIXEL);
    }

    @Test
    public void readsPictureSizeFromHeader() throws IOException {
        assertEquals(new Dimension(300, 100), ExcelPicture.readPictureInfo(picture(300, 100, PNG)).size());
    }

    @Test
    public void readsJpegPictureType() throws IOException {
        assertEquals(Workbook.PICTURE_TYPE_JPEG, ExcelPicture.readPictureInfo(picture(30, 10, JPEG)).type());
    }

    @Test
    public void unreadablePictureHasNoSizeAndPngType() {
        ExcelPicture.PictureInfo info = ExcelPicture.readPictureInfo(UNREADABLE_PICTURE);

        assertEquals(new ExcelPicture.PictureInfo(new Dimension(), Workbook.PICTURE_TYPE_PNG), info);
    }

    private XSSFCell createCell() {
        Row row = sheet.createRow(0);
        return (XSSFCell) row.createCell(0);
    }

    private XSSFClientAnchor pictureAnchor() {
        return ((XSSFPicture) sheet.getDrawingPatriarch().getShapes().get(0)).getClientAnchor();
    }

    private double columnWidthInEmu() {
        return Math.round(sheet.getColumnWidthInPixels(0)) * (double) Units.EMU_PER_PIXEL;
    }

    private static double rowHeightInEmu(XSSFCell cell) {
        return Math.round(Units.pointsToPixel(cell.getRow().getHeightInPoints())) * (double) Units.EMU_PER_PIXEL;
    }

    private static byte[] picture(int width, int height, String format) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out);
            return out.toByteArray();
        }
    }
}
