/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.report.search.impl;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.helper.impl.AttributeExtractorServiceImpl.AttributeExtractorStructure;

/**
 * Unit tests of {@link ExcelReportSearchRenderer#readHeader(Sheet, QName)}: the entity type a sheet exports.
 *
 * @author matthieu
 */
public class ExcelReportSearchRendererTest {

	private static final String PACK_URI = "http://www.bcpg.fr/model/pack/1.0";

	private static final String PACK_PREFIX = "pack";

	private static final String LIST_TYPE = "pack:packagingComponentList";

	private static final QName FINISHED_PRODUCT = QName.createQName(BeCPGModel.BECPG_URI, "finishedProduct");

	@Mock
	private NamespaceService namespaceService;

	@Mock
	private EntityDictionaryService entityDictionaryService;

	@Mock
	private AttributeExtractorService attributeExtractorService;

	@InjectMocks
	private ExcelReportSearchRenderer renderer;

	private AutoCloseable mocks;

	private XSSFWorkbook workbook;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(namespaceService.getNamespaceURI(PACK_PREFIX)).thenReturn(PACK_URI);
		when(entityDictionaryService.isSubClass(QName.createQName(PACK_URI, "packagingComponentList"), BeCPGModel.TYPE_ENTITYLIST_ITEM))
				.thenReturn(true);
		AttributeExtractorStructure keyColumn = keyColumn();
		when(attributeExtractorService.readExtractStructure(any(QName.class), anyList())).thenReturn(new ArrayList<>(List.of(keyColumn)));
		workbook = new XSSFWorkbook();
	}

	@After
	public void tearDown() throws Exception {
		if (workbook != null) {
			workbook.close();
		}
		mocks.close();
	}

	@Test
	public void aListSheetWithoutAnEntitySheetBeforeItExportsEveryEntity() {
		assertEquals(BeCPGModel.TYPE_ENTITY_V2, renderer.readHeader(listSheet(), null).getMainType());
	}

	@Test
	public void aListSheetKeepsTheTypeOfTheEntitySheetBeforeIt() {
		assertEquals(FINISHED_PRODUCT, renderer.readHeader(listSheet(), FINISHED_PRODUCT).getMainType());
	}

	private Sheet listSheet() {
		Sheet sheet = workbook.createSheet();
		Row type = sheet.createRow(0);
		type.createCell(0).setCellValue("TYPE");
		type.createCell(1).setCellValue(LIST_TYPE);
		Row columns = sheet.createRow(1);
		columns.createCell(0).setCellValue("COLUMNS");
		columns.createCell(1).setCellValue("bcpg:code");
		sheet.createRow(2).createCell(0).setCellValue("#");
		return sheet;
	}

	private AttributeExtractorStructure keyColumn() {
		PropertyDefinition code = mock(PropertyDefinition.class);
		when(code.getName()).thenReturn(BeCPGModel.PROP_CODE);
		AttributeExtractorStructure column = mock(AttributeExtractorStructure.class);
		when(column.getFieldDef()).thenReturn(code);
		return column;
	}
}
