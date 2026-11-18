package fr.becpg.repo.importer.impl;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Test;

public class ImportExcelFileReaderTest {

	@Test
	public void valuesMarkerIsAStringFirstCell() throws Exception {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			XSSFSheet sheet = workbook.createSheet();
			Row marker = sheet.createRow(0);
			marker.createCell(0).setCellValue("VALUES");
			Row numeric = sheet.createRow(1);
			numeric.createCell(0).setCellValue(12.5d);
			Row text = sheet.createRow(2);
			text.createCell(0).setCellValue("PF-001");

			assertTrue(ImportExcelFileReader.isValuesMarker(marker));
			assertFalse(ImportExcelFileReader.isValuesMarker(numeric));
			assertFalse(ImportExcelFileReader.isValuesMarker(text));
			assertFalse(ImportExcelFileReader.isValuesMarker(sheet.createRow(3)));
			assertFalse(ImportExcelFileReader.isValuesMarker(null));
		}
	}
}
