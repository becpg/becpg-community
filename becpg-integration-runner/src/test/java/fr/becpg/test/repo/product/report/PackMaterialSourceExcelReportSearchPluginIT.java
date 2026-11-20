package fr.becpg.test.repo.product.report;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.PlmRepoConsts;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.product.ProductService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.report.search.ExportSearchService;
import fr.becpg.report.client.ReportFormat;
import fr.becpg.test.PLMBaseTestCase;

/**
 * Integration test of the sheet of the Citeo export that details each material by what brings
 * it. It needs the repository: the breakdown is formulated from real packagings and written
 * through the search export.
 *
 * @author matthieu
 */
public class PackMaterialSourceExcelReportSearchPluginIT extends PLMBaseTestCase {

	private static final String HEADER_VALUES = "VALUES";

	private static final String XLSX_EXTENSION = ".xlsx";

	private static final String EXPORT_PRODUCTS_FOLDER_PATH = "/app:company_home/cm:System/cm:Reports/cm:ExportSearch/cm:ExportProducts";

	private static final String MATERIAL_SOURCES_PARAMETER = "MaterialSources";

	private static final String MATERIAL_SOURCE_LEAVES_PARAMETER = "MaterialSourceLeaves";

	private static final String PARAMETER_ROW_MARKER = "TYPE";

	/** Columns of the sheet, the marker of the row being the first one. */
	private static final int SOURCE_LEVEL_COLUMN = 9;

	private static final int SOURCE_WEIGHT_COLUMN = 10;

	/** Columns of the sheet listing the final components, the marker of the row being the first one. */
	private static final int LEAF_PACKAGING_CODE_COLUMN = 7;

	private static final int LEAF_WEIGHT_COLUMN = 37;

	private static final int LEAF_LEVEL_COLUMN = 38;

	/** #38156 The "brought by" columns repeated the packaging column: they are no longer exported on this sheet. */
	private static final String MATERIAL_SOURCE_PARENT_FIELD = "dyn_materialSourceParent";

	private static final double ROUNDING = 1000d;

	private static final String PLASTIC = "Plastic";

	private static final String GLASS = "Glass";

	@Autowired
	private NodeService nodeService;

	@Autowired
	private ExportSearchService exportSearchService;

	@Autowired
	private ProductService productService;

	/**
	 * Two pumps per product, each made of a 6 g cap and two 2 g springs of the same plastic: the
	 * sheet lists the pump, then the two components its plastic comes from.
	 */
	@Test
	public void testEachMaterialIsDetailedByPackagingAndComponent() throws IOException {
		NodeRef productNodeRef = createProductWithAPump();

		List<double[]> rows = sourceRows(exportProduct(findCiteoReportTpl(), productNodeRef), MATERIAL_SOURCES_PARAMETER, SOURCE_LEVEL_COLUMN,
				SOURCE_WEIGHT_COLUMN);

		assertEquals("One row for the pump and one for each of its two components", 3, rows.size());
		assertEquals("The pump brings its 10 g of plastic twice", List.of(20d), weightsAtLevel(rows, 0));
		assertEquals("of which the springs account for 8 g and the caps for 12 g", List.of(8d, 12d), weightsAtLevel(rows, 1));
	}

	/**
	 * A bottle made of a 20 g glass cap and a 40 g plastic flask: the sheet of the final
	 * components lists the cap and the flask under the code of the bottle, never the bottle itself.
	 */
	@Test
	public void testOnlyTheFinalComponentsAreListed() throws IOException {
		NodeRef bottleNodeRef = createBottle();
		NodeRef productNodeRef = createProductWith(bottleNodeRef, 1d);
		String bottleCode = inReadTx(() -> (String) nodeService.getProperty(bottleNodeRef, BeCPGModel.PROP_CODE));
		byte[] reportData = exportProduct(findCiteoReportTpl(), productNodeRef);

		List<double[]> rows = sourceRows(reportData, MATERIAL_SOURCE_LEAVES_PARAMETER, LEAF_LEVEL_COLUMN, LEAF_WEIGHT_COLUMN);

		assertEquals("One row for the cap and one for the flask", 2, rows.size());
		assertTrue("The bottle is detailed by its components", weightsAtLevel(rows, 0).isEmpty());
		assertEquals("The cap brings 20 g of glass and the flask 40 g of plastic", List.of(20d, 40d), weightsAtLevel(rows, 1));
		assertEquals("Each component is listed with the bottle as packaging", List.of(bottleCode, bottleCode),
				textColumn(reportData, LEAF_PACKAGING_CODE_COLUMN));
	}

	/**
	 * #38156 The sheet of the final components has no "brought by" column any more: it repeated the
	 * packaging column.
	 */
	@Test
	public void testFinalComponentsSheetHasNoBroughtByColumn() throws IOException {
		byte[] reportData = exportProduct(findCiteoReportTpl(), createProductWith(createBottle(), 1d));

		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(reportData))) {
			for (Row row : materialSourcesSheet(workbook, MATERIAL_SOURCE_LEAVES_PARAMETER)) {
				for (Cell cell : row) {
					assertFalse("Unexpected column " + cell.getAddress(), cell.toString().startsWith(MATERIAL_SOURCE_PARENT_FIELD));
				}
			}
		}
	}

	private NodeRef createBottle() {
		NodeRef bottleNodeRef = inWriteTx(() -> {
			PackagingMaterialData bottle = PackagingMaterialData.build().withName("Bottle detailed by component");
			bottle.setPackagingComponentList(
					new ArrayList<>(List.of(PackagingComponentListDataItem.build().withTare(20d, TareUnit.g).withMaterial(createPackMaterial(GLASS)),
							PackagingComponentListDataItem.build().withTare(40d, TareUnit.g).withMaterial(createPackMaterial(PLASTIC)))));
			return alfrescoRepository.create(getTestFolderNodeRef(), bottle).getNodeRef();
		});
		return formulated(bottleNodeRef);
	}

	private NodeRef createProductWith(NodeRef packagingNodeRef, double qty) {
		NodeRef productNodeRef = inWriteTx(() -> {
			FinishedProductData product = FinishedProductData.build().withName("Product listed by final component").withUnit(ProductUnit.P)
					.withQty(1d).withPackagingList(List.of(PackagingListDataItem.build().withQty(qty).withUnit(ProductUnit.P)
							.withPkgLevel(PackagingLevel.Primary).withProduct(packagingNodeRef)));
			return alfrescoRepository.create(getTestFolderNodeRef(), product).getNodeRef();
		});
		return formulated(productNodeRef);
	}

	private NodeRef formulated(NodeRef productNodeRef) {
		inWriteTx(() -> {
			productService.formulate(productNodeRef);
			return null;
		});
		return productNodeRef;
	}

	private NodeRef createProductWithAPump() {
		NodeRef pumpNodeRef = inWriteTx(() -> {
			NodeRef plastic = createPackMaterial(PLASTIC);
			PackagingMaterialData pump = PackagingMaterialData.build().withName("Pump detailed by component");
			pump.setPackagingComponentList(
					new ArrayList<>(List.of(PackagingComponentListDataItem.build().withTare(6d, TareUnit.g).withMaterial(plastic),
							PackagingComponentListDataItem.build().withQty(2d).withTare(2d, TareUnit.g).withMaterial(plastic))));
			return alfrescoRepository.create(getTestFolderNodeRef(), pump).getNodeRef();
		});
		return createProductWith(formulated(pumpNodeRef), 2d);
	}

	private NodeRef createPackMaterial(String name) {
		return nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS,
				PackModel.TYPE_PACKAGING_MATERIAL, Map.of(BeCPGModel.PROP_LV_VALUE, name)).getChildRef();
	}

	private byte[] exportProduct(NodeRef reportTpl, NodeRef productNodeRef) {
		return inReadTx(() -> {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			exportSearchService.createReport(PLMModel.TYPE_FINISHEDPRODUCT, reportTpl, List.of(productNodeRef), ReportFormat.XLSX, out, null);
			return out.toByteArray();
		});
	}

	/** Depth and weight of each row written on the sheet declaring the given parameter. */
	private List<double[]> sourceRows(byte[] reportData, String sheetParameter, int levelColumn, int weightColumn) throws IOException {
		List<double[]> rows = new ArrayList<>();
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(reportData))) {
			for (Row row : valueRows(materialSourcesSheet(workbook, sheetParameter))) {
				rows.add(new double[] { row.getCell(levelColumn).getNumericCellValue(), row.getCell(weightColumn).getNumericCellValue() });
			}
		}
		return rows;
	}

	/** Text of a column on each row of the sheet listing the final components. */
	private List<String> textColumn(byte[] reportData, int column) throws IOException {
		List<String> values = new ArrayList<>();
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(reportData))) {
			for (Row row : valueRows(materialSourcesSheet(workbook, MATERIAL_SOURCE_LEAVES_PARAMETER))) {
				values.add(Objects.toString(row.getCell(column), ""));
			}
		}
		return values;
	}

	private List<Row> valueRows(XSSFSheet sheet) {
		List<Row> rows = new ArrayList<>();
		for (Row row : sheet) {
			Cell marker = row.getCell(0);
			if ((marker != null) && HEADER_VALUES.equals(marker.getStringCellValue())) {
				rows.add(row);
			}
		}
		return rows;
	}

	private XSSFSheet materialSourcesSheet(XSSFWorkbook workbook, String sheetParameter) {
		for (int index = 0; index < workbook.getNumberOfSheets(); index++) {
			Row parameters = workbook.getSheetAt(index).getRow(0);
			Cell parameter = parameters != null ? parameters.getCell(2) : null;
			if ((parameter != null) && PARAMETER_ROW_MARKER.equals(parameters.getCell(0).getStringCellValue())
					&& sheetParameter.equals(parameter.toString())) {
				return workbook.getSheetAt(index);
			}
		}
		throw new AssertionError("The Citeo export should hold a sheet declaring " + sheetParameter);
	}

	private List<Double> weightsAtLevel(List<double[]> rows, int level) {
		List<Double> weights = new ArrayList<>();
		for (double[] row : rows) {
			if ((int) row[0] == level) {
				weights.add(Math.round(row[1] * ROUNDING) / ROUNDING);
			}
		}
		Collections.sort(weights);
		return weights;
	}

	private NodeRef findCiteoReportTpl() {
		NodeRef templateFolder = repoService.getFolderByPath(EXPORT_PRODUCTS_FOLDER_PATH);
		assertNotNull("Export products template folder should exist", templateFolder);

		String templateName = TranslateHelper.getTranslatedPath(PlmRepoConsts.PATH_REPORTS_EXPORT_SEARCH_CITEO) + XLSX_EXTENSION;
		NodeRef template = nodeService.getChildByName(templateFolder, ContentModel.ASSOC_CONTAINS, templateName);
		if (template == null) {
			template = nodeService.getChildByName(templateFolder, ContentModel.ASSOC_CONTAINS, templateName + RepoConsts.INITIAL_VERSION);
		}
		assertNotNull("ExportCiteo template should exist (looked for " + templateName + ")", template);
		return template;
	}
}
