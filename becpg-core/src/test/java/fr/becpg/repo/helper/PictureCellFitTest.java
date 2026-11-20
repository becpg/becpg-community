package fr.becpg.repo.helper;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Unit tests for {@link PictureCellFit}.
 */
public class PictureCellFitTest {

    @Test
    public void widePictureTakesCellWidthAndIsCentredVertically() {
        assertEquals(new PictureCellFit(0, 25, 200, 50), PictureCellFit.fit(400, 100, 200, 100));
    }

    @Test
    public void tallPictureTakesCellHeightAndIsCentredHorizontally() {
        assertEquals(new PictureCellFit(75, 0, 50, 100), PictureCellFit.fit(100, 200, 200, 100));
    }

    @Test
    public void smallPictureIsScaledUpWithoutDistortion() {
        assertEquals(new PictureCellFit(50, 0, 100, 100), PictureCellFit.fit(10, 10, 200, 100));
    }

    @Test
    public void pictureOfUnknownSizeFillsTheCell() {
        assertEquals(new PictureCellFit(0, 0, 200, 100), PictureCellFit.fit(0, 0, 200, 100));
    }

    @Test
    public void emptyCellGivesAOnePixelBox() {
        assertEquals(new PictureCellFit(0, 0, 1, 1), PictureCellFit.fit(300, 100, 0, 0));
    }
}
