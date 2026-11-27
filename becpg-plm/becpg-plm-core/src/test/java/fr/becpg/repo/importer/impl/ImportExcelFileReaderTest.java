package fr.becpg.repo.importer.impl;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.QName;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Test;

import fr.becpg.config.format.PropertyFormats;
import fr.becpg.config.mapping.AbstractAttributeMapping;
import fr.becpg.config.mapping.AttributeMapping;
import fr.becpg.repo.importer.ImporterException;

public class ImportExcelFileReaderTest {

	private static final String ASSOC_COLUMN = "survey:slQuestion";
	private static final String QUANTITY_COLUMN = "bcpg:productQty";
	private static final String CODE_COLUMN = "bcpg:erpCode";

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

	@Test
	public void associationAndTextColumnsAreReadAsPlainNumbers() {
		assertTrue(ImportExcelFileReader.isReadAsPlainNumber(associationMapping()));
		assertTrue(ImportExcelFileReader.isReadAsPlainNumber(propertyMapping(CODE_COLUMN, DataTypeDefinition.TEXT)));
		assertTrue(ImportExcelFileReader.isReadAsPlainNumber(propertyMapping(CODE_COLUMN, DataTypeDefinition.MLTEXT)));
		assertTrue(ImportExcelFileReader.isReadAsPlainNumber(propertyMapping(CODE_COLUMN, DataTypeDefinition.NODE_REF)));
	}

	@Test
	public void quantityAndUnmappedColumnsAreNotReadAsPlainNumbers() {
		assertFalse(ImportExcelFileReader.isReadAsPlainNumber(propertyMapping(QUANTITY_COLUMN, DataTypeDefinition.DOUBLE)));
		assertFalse(ImportExcelFileReader.isReadAsPlainNumber(null));
	}

	@Test
	public void numericCodeInAssociationColumnKeepsNoThousandsSeparator() throws IOException, ImporterException {
		Locale previous = Locale.getDefault();
		Locale.setDefault(Locale.FRANCE);
		try {
			ImportExcelFileReader reader = readerOf(2426d, 1234.5d);
			List<AbstractAttributeMapping> columns = List.of(associationMapping(),
					propertyMapping(QUANTITY_COLUMN, DataTypeDefinition.DOUBLE));

			String[] line = reader.getLineAt(0, columns);

			String formattedQuantity = new PropertyFormats(true).formatDecimal(1234.5d);
			assertArrayEquals(new String[] { "", "2426", formattedQuantity }, line);
		} finally {
			Locale.setDefault(previous);
		}
	}

	private static ImportExcelFileReader readerOf(double assocValue, double quantityValue) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Row row = workbook.createSheet().createRow(0);
			row.createCell(0).setCellValue("");
			row.createCell(1).setCellValue(assocValue);
			row.createCell(2).setCellValue(quantityValue);
			workbook.write(out);
			return new ImportExcelFileReader(new ByteArrayInputStream(out.toByteArray()), new PropertyFormats(true));
		}
	}

	private static AbstractAttributeMapping associationMapping() {
		return new AttributeMapping(ASSOC_COLUMN, mock(AssociationDefinition.class));
	}

	private static AbstractAttributeMapping propertyMapping(String id, QName dataType) {
		DataTypeDefinition dataTypeDefinition = mock(DataTypeDefinition.class);
		when(dataTypeDefinition.getName()).thenReturn(dataType);
		PropertyDefinition propertyDefinition = mock(PropertyDefinition.class);
		when(propertyDefinition.getDataType()).thenReturn(dataTypeDefinition);
		return new AttributeMapping(id, propertyDefinition);
	}
}
