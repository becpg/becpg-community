package fr.becpg.repo.helper;

/**
 * Size and position of a picture scaled to fit inside a cell while keeping its aspect ratio.
 * <p>
 * All values are in pixels; the offsets are relative to the top left corner of the cell and centre
 * the picture in it.
 *
 * @param offsetX horizontal offset of the picture inside the cell
 * @param offsetY vertical offset of the picture inside the cell
 * @param width scaled width of the picture
 * @param height scaled height of the picture
 */
public record PictureCellFit(int offsetX, int offsetY, int width, int height) {

    /**
     * Scales a picture to the largest size that fits in the cell without distorting it.
     * <p>
     * When the picture size is unknown, the picture fills the whole cell.
     *
     * @param pictureWidth width of the picture, 0 when unknown
     * @param pictureHeight height of the picture, 0 when unknown
     * @param cellWidth width of the cell
     * @param cellHeight height of the cell
     * @return the size and position of the picture in the cell
     */
    public static PictureCellFit fit(int pictureWidth, int pictureHeight, int cellWidth, int cellHeight) {
        int boxWidth = Math.max(cellWidth, 1);
        int boxHeight = Math.max(cellHeight, 1);
        if ((pictureWidth <= 0) || (pictureHeight <= 0)) {
            return new PictureCellFit(0, 0, boxWidth, boxHeight);
        }
        double scale = Math.min((double) boxWidth / pictureWidth, (double) boxHeight / pictureHeight);
        int width = Math.max(1, (int) Math.floor(pictureWidth * scale));
        int height = Math.max(1, (int) Math.floor(pictureHeight * scale));
        return new PictureCellFit((boxWidth - width) / 2, (boxHeight - height) / 2, width, height);
    }
}
