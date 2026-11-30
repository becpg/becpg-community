package fr.becpg.repo.importer.impl;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.ContentWriter;
import org.alfresco.service.namespace.QName;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import fr.becpg.config.format.PropertyFormats;
import fr.becpg.config.mapping.AbstractAttributeMapping;
import fr.becpg.repo.helper.ExcelHelper;
import fr.becpg.repo.importer.ImportFileReader;
import fr.becpg.repo.importer.ImporterException;

/**
 * <p>ImportExcelFileReader class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class ImportExcelFileReader implements ImportFileReader {

	private XSSFWorkbook workbook;
	private XSSFSheet sheet;
	private XSSFCellStyle errorCellStyle;

	private static final String PLAIN_NUMBER_PATTERN = "#########.###";

	private PropertyFormats propertyFormats;

	/**
	 * <p>Constructor for ImportExcelFileReader.</p>
	 *
	 * @param is a {@link java.io.InputStream} object.
	 * @param propertyFormats a {@link fr.becpg.config.format.PropertyFormats} object.
	 * @throws java.io.IOException if any.
	 */
	public ImportExcelFileReader(InputStream is, PropertyFormats propertyFormats) throws IOException {
		workbook = new XSSFWorkbook(is);
		if (workbook.getNumberOfSheets() > 0) {
			sheet = workbook.getSheetAt(workbook.getNumberOfSheets() - 1);
		}
		this.propertyFormats = propertyFormats;
		
		errorCellStyle = workbook.createCellStyle();
		errorCellStyle.setFillForegroundColor(ExcelHelper.createRedColor());
		errorCellStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
	}

	/** {@inheritDoc} */
	@Override
	public String[] getLineAt(int importIndex, List<AbstractAttributeMapping> columns) throws ImporterException{
		String[] line = null;
		if (sheet != null && importIndex < getTotalLineCount()) {
			Row row = sheet.getRow(importIndex);
			if (row != null) {
				line = extractRow(row,columns);
			} else {
				line = new String[1];
				line[0] = "";
			}
		}
		return line;
	}

	/**
	 * <p>extractRow.</p>
	 *
	 * @param row a {@link org.apache.poi.ss.usermodel.Row} object
	 * @param columns a {@link java.util.List} object
	 * @return an array of {@link java.lang.String} objects
	 */
	private String[] extractRow(Row row, List<AbstractAttributeMapping> columns) {
		
		List<String> line = new ArrayList<>();
		for (int i = 0; i < row.getLastCellNum(); i++) {
			Cell cell = row.getCell(i);
			if (cell == null) {
				line.add("");
			} else {
				
				AbstractAttributeMapping attributeMapping = null;
				if(columns!=null && columns.size()>(i-1) && i>0){
				  attributeMapping = columns.get(i-1);	
				}

				CellType cellType = cell.getCellType();
				
				if(cellType == CellType.FORMULA){
					cellType = cell.getCachedFormulaResultType();
				}
				
				switch (cellType) {
				case  BLANK:
					line.add("");
					break;
				case BOOLEAN:
					line.add("" + cell.getBooleanCellValue());
					break;
				case NUMERIC:	
					if (isReadAsPlainNumber(attributeMapping)) {
						line.add(new DecimalFormat(PLAIN_NUMBER_PATTERN).format(cell.getNumericCellValue()));
					} else	
					if (DateUtil.isCellDateFormatted(cell) || DateUtil.isCellInternalDateFormatted(cell)) {
						line.add(propertyFormats.formatDateTime(cell.getDateCellValue()));
					} else {
						line.add(propertyFormats.formatDecimal(cell.getNumericCellValue()));
					}
					break;
				case STRING:
					line.add(cell.getStringCellValue());
					break;
				default:
					line.add("");
					break;
				}
			}

		}
		return line.toArray(new String[line.size()]);
	}

	/**
	 * A numeric cell is read without thousands separator when it feeds a text, a node reference or
	 * an association: the value is an identifier (code, ERP code) matched as typed, not a quantity
	 * to format with the server locale.
	 *
	 * @param attributeMapping the mapping of the cell column, null when the column is not mapped
	 * @return true if the numeric cell must be read as a plain number
	 */
	static boolean isReadAsPlainNumber(AbstractAttributeMapping attributeMapping) {
		if (attributeMapping == null) {
			return false;
		}
		if (attributeMapping.getAttribute() instanceof AssociationDefinition) {
			return true;
		}
		if (attributeMapping.getAttribute() instanceof PropertyDefinition propertyDefinition) {
			QName dataType = propertyDefinition.getDataType().getName();
			return DataTypeDefinition.TEXT.equals(dataType) || DataTypeDefinition.MLTEXT.equals(dataType)
					|| DataTypeDefinition.NODE_REF.equals(dataType);
		}
		return false;
	}

	/**
	 * A row holds the "VALUES" marker when its first cell is the string VALUES; a numeric or formula
	 * first cell (any data row) is not the marker.
	 *
	 * @param row the row to check, null for an empty row
	 * @return true if the row is the "VALUES" marker
	 */
	static boolean isValuesMarker(Row row) {
		if (row == null) {
			return false;
		}
		Cell cell = row.getCell(0);
		return cell != null && cell.getCellType() == CellType.STRING && "VALUES".equals(cell.getStringCellValue());
	}

	/** {@inheritDoc} */
	@Override
	public int getTotalLineCount() {
		int rowCount = sheet.getLastRowNum() ;
		
		while (rowCount > 2) {
			if (isValuesMarker(sheet.getRow(rowCount))) {
				break;
			}
			rowCount --;
		}
		return rowCount + 1;
	}

	/** {@inheritDoc} */
	@Override
	public void reportError(int importIndex, String errorMsg, int columnIdx) {
		if (sheet != null && importIndex < sheet.getLastRowNum() + 1) {
			Row row = sheet.getRow(importIndex);
			if (row != null) {
				Cell cell = row.createCell(columnIdx + 1);
				cell.setCellValue(errorMsg);

				for (int i = 0; i < row.getLastCellNum(); i++) {
					cell = row.getCell(i);
					if (cell != null) {
						cell.setCellStyle(errorCellStyle);
					}
				}
			}

		}
	}

	/** {@inheritDoc} */
	@Override
	public void writeErrorInFile(ContentWriter writer) throws IOException {
		if (workbook != null) {

			try (OutputStream out = writer.getContentOutputStream()) {
				workbook.write(out);
			}

		}
	}

	/** {@inheritDoc} */
	@Override
	public void reportSuccess(int index, int columnIdx) {
		if (sheet != null && index < sheet.getLastRowNum() + 1) {
			Row row = sheet.getRow(index);
			if (row != null) {
				XSSFCellStyle style = workbook.createCellStyle();

				style.setFillForegroundColor(ExcelHelper.createGreenColor());
				style.setFillPattern(FillPatternType.SOLID_FOREGROUND);

				for (int i = 0; i < row.getLastCellNum(); i++) {
					Cell cell = row.getCell(i);
					if (cell != null) {
						cell.setCellStyle(style);
					}
				}
			}

		}

	}

}
