/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.report.search.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.download.DownloadStatusUpdateService;
import org.alfresco.repo.download.DownloadStorage;
import org.alfresco.repo.transaction.RetryingTransactionHelper;
import org.alfresco.repo.transaction.RetryingTransactionHelper.RetryingTransactionCallback;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.apache.poi.ss.SpreadsheetVersion;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.report.search.impl.ExcelReportSearchRenderer;
import fr.becpg.repo.report.search.impl.ExcelReportSearchRenderer.ExcelSheetExportContext;

/**
 * Unit tests for {@link ExcelSearchDownloadExporter}.
 */
public class ExcelSearchDownloadExporterTest {

	private static final String DATA_SHEET = "Products";
	private static final String COVER_SHEET = "Cover";
	private static final QName MAIN_TYPE = QName.createQName("http://www.bcpg.fr/model/becpg/1.0", "finishedProduct");
	private static final NodeRef DOWNLOAD_NODE_REF = new NodeRef("workspace://SpacesStore/download-node");
	private static final NodeRef TEMPLATE_NODE_REF = new NodeRef("workspace://SpacesStore/template-node");
	private static final NodeRef ENTITY_NODE_REF = new NodeRef("workspace://SpacesStore/entity-node");

	private RetryingTransactionHelper transactionHelper;
	private DownloadStatusUpdateService updateService;
	private DownloadStorage downloadStorage;
	private ContentService contentService;
	private ExcelReportSearchRenderer renderer;
	private File outputFile;

	@Before
	public void setUp() throws IOException {
		transactionHelper = mock(RetryingTransactionHelper.class);
		when(transactionHelper.doInTransaction(any(), anyBoolean(), anyBoolean())).thenAnswer(invocation -> {
			RetryingTransactionCallback<?> callback = invocation.getArgument(0);
			return callback.execute();
		});

		updateService = mock(DownloadStatusUpdateService.class);
		downloadStorage = mock(DownloadStorage.class);
		contentService = mock(ContentService.class);
		renderer = mock(ExcelReportSearchRenderer.class);

		outputFile = Files.createTempFile("excel-search-exporter-test-", ".xlsx").toFile();
	}

	@After
	public void tearDown() throws IOException {
		if (outputFile != null) {
			Files.deleteIfExists(outputFile.toPath());
		}
	}

	@Test
	public void clearsExistingSampleRowsUnderHeaderBeforeStreaming() throws Exception {
		byte[] templateBytes = buildTemplate(workbook -> {
			XSSFSheet sheet = createDataSheetHeader(workbook, DATA_SHEET);
			for (int rownum = 3; rownum <= 15; rownum++) {
				sheet.createRow(rownum).createCell(0).setCellValue("stale-" + rownum);
			}
		});

		stubTemplateAndRenderer(templateBytes, 3);

		runExport(ENTITY_NODE_REF);

		try (XSSFWorkbook result = new XSSFWorkbook(outputFile)) {
			XSSFSheet sheet = result.getSheet(DATA_SHEET);
			assertEquals("Header Title", sheet.getRow(2).getCell(1).getStringCellValue());
			assertEquals(3, sheet.getLastRowNum());
			assertEquals(ENTITY_NODE_REF.toString(), sheet.getRow(3).getCell(1).getStringCellValue());
			assertNull(sheet.getRow(4));
		}
	}

	@Test
	public void clearsTrailingEmptyRowAtMaxExcelRowIndex() throws Exception {
		int maxRowIndex = SpreadsheetVersion.EXCEL2007.getLastRowIndex();
		byte[] templateBytes = buildTemplate(workbook -> {
			XSSFSheet sheet = createDataSheetHeader(workbook, DATA_SHEET);
			sheet.createRow(maxRowIndex);
		});

		stubTemplateAndRenderer(templateBytes, 3);

		runExport(ENTITY_NODE_REF);

		try (XSSFWorkbook result = new XSSFWorkbook(outputFile)) {
			XSSFSheet sheet = result.getSheet(DATA_SHEET);
			assertEquals(3, sheet.getLastRowNum());
			assertEquals(ENTITY_NODE_REF.toString(), sheet.getRow(3).getCell(1).getStringCellValue());
		}
	}

	@Test
	public void preservesCommentRowsBeforeFirstDataRowAndClearsRowsAfter() throws Exception {
		byte[] templateBytes = buildTemplate(workbook -> {
			XSSFSheet sheet = createDataSheetHeader(workbook, DATA_SHEET);
			sheet.createRow(3).createCell(0).setCellValue("#");
			sheet.createRow(4).createCell(0).setCellValue("#");
			sheet.createRow(5).createCell(0).setCellValue("stale-5");
			sheet.createRow(6).createCell(0).setCellValue("stale-6");
		});

		stubTemplateAndRenderer(templateBytes, 5);

		runExport(ENTITY_NODE_REF);

		try (XSSFWorkbook result = new XSSFWorkbook(outputFile)) {
			XSSFSheet sheet = result.getSheet(DATA_SHEET);
			assertEquals("#", sheet.getRow(3).getCell(0).getStringCellValue());
			assertEquals("#", sheet.getRow(4).getCell(0).getStringCellValue());
			assertEquals(5, sheet.getLastRowNum());
			assertEquals(ENTITY_NODE_REF.toString(), sheet.getRow(5).getCell(1).getStringCellValue());
		}
	}

	@Test
	public void leavesNonDataSheetsUntouched() throws Exception {
		byte[] templateBytes = buildTemplate(workbook -> {
			XSSFSheet cover = workbook.createSheet(COVER_SHEET);
			cover.createRow(0).createCell(0).setCellValue("Instructions");
			cover.createRow(5).createCell(0).setCellValue("Keep this row");

			XSSFSheet data = createDataSheetHeader(workbook, DATA_SHEET);
			data.createRow(3).createCell(0).setCellValue("stale-3");
		});

		stubTemplateAndRenderer(templateBytes, 3);

		runExport(ENTITY_NODE_REF);

		try (XSSFWorkbook result = new XSSFWorkbook(outputFile)) {
			XSSFSheet cover = result.getSheet(COVER_SHEET);
			assertNotNull(cover.getRow(5));
			assertEquals("Keep this row", cover.getRow(5).getCell(0).getStringCellValue());

			XSSFSheet data = result.getSheet(DATA_SHEET);
			assertEquals(3, data.getLastRowNum());
			assertEquals(ENTITY_NODE_REF.toString(), data.getRow(3).getCell(1).getStringCellValue());
		}
	}

	@Test
	public void removesMergedRegionsInClearedDataAreaWhileKeepingHeaderMerges() throws Exception {
		byte[] templateBytes = buildTemplate(workbook -> {
			XSSFSheet sheet = createDataSheetHeader(workbook, DATA_SHEET);
			sheet.addMergedRegion(new CellRangeAddress(2, 2, 1, 2));
			sheet.createRow(3).createCell(1).setCellValue("stale");
			sheet.addMergedRegion(new CellRangeAddress(3, 4, 1, 2));
		});

		stubTemplateAndRenderer(templateBytes, 3);

		runExport(ENTITY_NODE_REF);

		try (XSSFWorkbook result = new XSSFWorkbook(outputFile)) {
			XSSFSheet sheet = result.getSheet(DATA_SHEET);
			assertEquals(1, sheet.getNumMergedRegions());
			assertEquals(2, sheet.getMergedRegion(0).getFirstRow());
		}
	}

	private void runExport(NodeRef entityNodeRef) {
		ExcelSearchDownloadExporter exporter = new ExcelSearchDownloadExporter(transactionHelper, updateService, downloadStorage, contentService,
				renderer, DOWNLOAD_NODE_REF, TEMPLATE_NODE_REF, 1L);
		exporter.setTempFile(outputFile);

		try {
			exporter.startExport();
			exporter.startNode(entityNodeRef);
			exporter.endExport();
		} finally {
			exporter.releaseResources();
		}
	}

	private void stubTemplateAndRenderer(byte[] templateBytes, int firstDataRow) {
		ContentReader reader = mock(ContentReader.class);
		when(reader.getContentInputStream()).thenReturn(new ByteArrayInputStream(templateBytes));
		when(contentService.getReader(TEMPLATE_NODE_REF, ContentModel.PROP_CONTENT)).thenReturn(reader);

		ExcelReportSearchRenderer contextFactory = new ExcelReportSearchRenderer();
		when(renderer.readHeader(any(Sheet.class), any(), any())).thenAnswer(invocation -> {
			Sheet sheet = invocation.getArgument(0);
			if (!DATA_SHEET.equals(sheet.getSheetName())) {
				return null;
			}
			return contextFactory.new ExcelSheetExportContext(MAIN_TYPE, MAIN_TYPE, firstDataRow, Collections.emptyList(), null,
					Collections.emptyList());
		});

		when(renderer.fillSheet(any(Sheet.class), any(), any(ExcelSheetExportContext.class))).thenAnswer(invocation -> {
			Sheet sheet = invocation.getArgument(0);
			List<NodeRef> entities = invocation.getArgument(1);
			ExcelSheetExportContext ctx = invocation.getArgument(2);

			int rownum = ctx.getRownum();
			for (NodeRef entity : entities) {
				Row row = sheet.createRow(rownum++);
				row.createCell(0).setCellValue("VALUES");
				row.createCell(1).setCellValue(entity.toString());
			}
			ctx.setRownum(rownum);
			return ctx.getMainType();
		});
	}

	private XSSFSheet createDataSheetHeader(XSSFWorkbook workbook, String sheetName) {
		XSSFSheet sheet = workbook.createSheet(sheetName);
		Row typeRow = sheet.createRow(0);
		typeRow.createCell(0).setCellValue("TYPE");
		typeRow.createCell(1).setCellValue("bcpg:finishedProduct");

		Row fieldsRow = sheet.createRow(1);
		fieldsRow.createCell(1).setCellValue("cm:name");

		Row titlesRow = sheet.createRow(2);
		titlesRow.createCell(1).setCellValue("Header Title");

		return sheet;
	}

	private byte[] buildTemplate(WorkbookCustomizer customizer) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			customizer.customize(workbook);
			workbook.write(out);
			return out.toByteArray();
		}
	}

	@FunctionalInterface
	private interface WorkbookCustomizer {
		void customize(XSSFWorkbook workbook);
	}

}
