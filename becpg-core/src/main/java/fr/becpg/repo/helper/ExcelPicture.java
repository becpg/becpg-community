package fr.becpg.repo.helper;

import java.awt.Dimension;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.util.Units;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;

/**
 * Inserts a picture in an Excel cell, scaled to fit the cell without distortion.
 * <p>
 * The column keeps the width set by the template; it is sized automatically only when it still has
 * the default width. The row is raised to {@link #MIN_ROW_HEIGHT} when it is lower.
 */
public final class ExcelPicture {

    private static final Log logger = LogFactory.getLog(ExcelPicture.class);

    /** Minimum height of a row holding a picture, in twips (50 pt). */
    static final short MIN_ROW_HEIGHT = 1000;

    private static final int WIDTH_UNITS_PER_CHARACTER = 256;

    private static final String JPEG_FORMAT = "jpeg";

    private ExcelPicture() {
    }

    /**
     * Adds the picture to the cell.
     *
     * @param cell the cell receiving the picture
     * @param imageBytes the picture content
     */
    public static void addToCell(Cell cell, byte[] imageBytes) {
        Sheet sheet = cell.getSheet();
        raiseRowHeight(cell.getRow());
        autoSizeDefaultWidthColumn(sheet, cell.getColumnIndex());

        int cellWidth = Math.round(sheet.getColumnWidthInPixels(cell.getColumnIndex()));
        int cellHeight = (int) Math.round(Units.pointsToPixel(cell.getRow().getHeightInPoints()));
        PictureInfo picture = readPictureInfo(imageBytes);
        PictureCellFit fit = PictureCellFit.fit(picture.size().width, picture.size().height, cellWidth, cellHeight);

        int pictureId = sheet.getWorkbook().addPicture(imageBytes, picture.type());
        sheet.createDrawingPatriarch().createPicture(createAnchor(cell, fit), pictureId);
    }

    private static void raiseRowHeight(Row row) {
        if (row.getHeight() < MIN_ROW_HEIGHT) {
            row.setHeight(MIN_ROW_HEIGHT);
        }
    }

    private static void autoSizeDefaultWidthColumn(Sheet sheet, int columnIndex) {
        if (sheet.getColumnWidth(columnIndex) == (sheet.getDefaultColumnWidth() * WIDTH_UNITS_PER_CHARACTER)) {
            sheet.autoSizeColumn(columnIndex);
        }
    }

    private static ClientAnchor createAnchor(Cell cell, PictureCellFit fit) {
        XSSFClientAnchor anchor = new XSSFClientAnchor(toEmu(fit.offsetX()), toEmu(fit.offsetY()), toEmu(fit.offsetX() + fit.width()),
                toEmu(fit.offsetY() + fit.height()), cell.getColumnIndex(), cell.getRowIndex(), cell.getColumnIndex(), cell.getRowIndex());
        anchor.setAnchorType(ClientAnchor.AnchorType.MOVE_DONT_RESIZE);
        return anchor;
    }

    private static int toEmu(int pixels) {
        return pixels * Units.EMU_PER_PIXEL;
    }

    /**
     * Reads the size and the format of a picture from its header, without decoding it.
     *
     * @param imageBytes the picture content
     * @return the picture size and Excel picture type; 0 x 0 and PNG when the header cannot be read
     */
    static PictureInfo readPictureInfo(byte[] imageBytes) {
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(imageBytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (readers.hasNext()) {
                return readInfo(readers.next(), input);
            }
        } catch (IOException | RuntimeException e) {
            logger.warn("Cannot read the header of an exported picture: " + e.getMessage());
        }
        return new PictureInfo(new Dimension(), Workbook.PICTURE_TYPE_PNG);
    }

    private static PictureInfo readInfo(ImageReader reader, ImageInputStream input) throws IOException {
        try {
            reader.setInput(input, true, true);
            Dimension size = new Dimension(reader.getWidth(0), reader.getHeight(0));
            return new PictureInfo(size, toPictureType(reader.getFormatName()));
        } finally {
            reader.dispose();
        }
    }

    private static int toPictureType(String formatName) {
        return JPEG_FORMAT.equalsIgnoreCase(formatName) ? Workbook.PICTURE_TYPE_JPEG : Workbook.PICTURE_TYPE_PNG;
    }

    /**
     * Size and Excel picture type read from a picture header.
     *
     * @param size the picture size in pixels
     * @param type the {@link Workbook} picture type
     */
    record PictureInfo(Dimension size, int type) {
    }
}
