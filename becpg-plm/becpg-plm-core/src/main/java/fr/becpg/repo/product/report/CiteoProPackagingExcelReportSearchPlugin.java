/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.namespace.QName;
import org.apache.poi.ss.usermodel.Sheet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.GS1Model;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.ExcelHelper.ExcelCellStyles;
import fr.becpg.repo.helper.impl.AttributeExtractorServiceImpl.AttributeExtractorStructure;
import fr.becpg.repo.report.search.impl.DefaultExcelReportSearchPlugin;
import fr.becpg.repo.report.search.impl.ExcelExportCache;

/**
 * <p>Exports the professional packagings of the products found, one row per packaging reference,
 * in the shape of the Citeo Pro identification template ("Recensement" sheet).</p>
 * <p>A sheet of type {@code bcpg:packagingList} asks for it with the {@value #PARAM_PRO_PACKAGINGS}
 * parameter on its {@code TYPE} row. The key column of a row is the name of the packaging; the
 * {@code dyn_citeoPro*} columns give its Citeo Pro typology, whether it is reusable or held dangerous
 * goods ({@code 1} or {@code 0}), its weight in kilos by material column of the template, its code and
 * the codes of the products using it. The template turns them into the values Citeo expects.</p>
 * <p>The packagings are listed by {@link CiteoProPackagingCollector}: the tertiary level, kits
 * unfolded, reused packaging left out. A packaging the user exporting may not read is left out.</p>
 *
 * @author matthieu
 */
@Service
public class CiteoProPackagingExcelReportSearchPlugin extends DefaultExcelReportSearchPlugin {

	/** Sheet parameter asking for the professional packagings of the products */
	public static final String PARAM_PRO_PACKAGINGS = "CiteoProPackagings";

	/** Citeo Pro typology of the packaging, read from its GS1 packaging type code */
	public static final String COLUMN_TYPOLOGY = "dyn_citeoProTypology";

	/** {@code 1} for a packaging marked returnable, {@code 0} otherwise */
	public static final String COLUMN_REUSABLE = "dyn_citeoProReusable";

	/** {@code 1} for a packaging that held dangerous goods, {@code 0} otherwise */
	public static final String COLUMN_DANGEROUS = "dyn_citeoProDangerous";

	/** Prefix of the weight columns, followed by the name of a {@link CiteoProMaterialFamily}: kilos per packaging */
	public static final String COLUMN_WEIGHT_PREFIX = "dyn_citeoProWeight_";

	/** beCPG code of the packaging */
	public static final String COLUMN_CODE = "dyn_citeoProCode";

	/** beCPG codes of the products using the packaging */
	public static final String COLUMN_PRODUCTS = "dyn_citeoProProducts";

	private static final String CODE_SEPARATOR = ", ";

	private static final double YES = 1d;

	private static final double NO = 0d;

	private static final String FORMULA_PREFIX = "formula";

	private static final String DYNAMIC_PREFIX = "dyn_";

	@Autowired
	private CiteoProPackagingCollector packagingCollector;

	/** {@inheritDoc} */
	@Override
	public boolean isDefault() {
		return false;
	}

	/** {@inheritDoc} */
	@Override
	public boolean isApplicable(QName itemType, String[] parameters) {
		if (!PLMModel.TYPE_PACKAGINGLIST.equals(itemType) || (parameters == null)) {
			return false;
		}
		for (String parameter : parameters) {
			if ((parameter != null) && parameter.contains(PARAM_PRO_PACKAGINGS)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * {@inheritDoc}
	 * Writes one row per professional packaging of the products found, whatever the number of products using it.
	 */
	@Override
	public int fillSheet(Sheet sheet, List<NodeRef> searchResults, QName mainType, QName itemType, int rownum, String[] parameters,
			AttributeExtractorStructure keyColumn, List<AttributeExtractorStructure> metadataFields, ExcelExportCache cache) {
		ExcelCellStyles excelCellStyles = cache.getCellStyles(sheet.getWorkbook());
		int currentRownum = rownum;
		for (Map.Entry<NodeRef, Set<NodeRef>> packaging : packagingCollector.professionalPackagingsOf(productsOf(searchResults, mainType)).entrySet()) {
			if (!isReadable(packaging.getKey())) {
				continue;
			}
			Map<String, Object> item = packagingColumns(packaging.getKey(), packaging.getValue());
			addFormulaColumns(packaging.getKey(), metadataFields, item);
			currentRownum = createEmptyEntityRow(sheet, currentRownum, attributeExtractorService.extractPropName(packaging.getKey()), metadataFields,
					item, excelCellStyles);
		}
		return currentRownum;
	}

	private List<NodeRef> productsOf(List<NodeRef> searchResults, QName mainType) {
		List<NodeRef> products = new ArrayList<>();
		for (NodeRef nodeRef : searchResults) {
			if (nodeService.exists(nodeRef) && entityDictionaryService.isSubClass(nodeService.getType(nodeRef), mainType)) {
				products.add(nodeRef);
			}
		}
		return products;
	}

	private Map<String, Object> packagingColumns(NodeRef packaging, Set<NodeRef> products) {
		Map<String, Object> columns = new LinkedHashMap<>();
		columns.put(COLUMN_TYPOLOGY, CiteoProTypology.ofGs1Code((String) nodeService.getProperty(packaging, GS1Model.PROP_PACKAGING_TYPE_CODE))
				.map(CiteoProTypology::getLabel).orElse(null));
		columns.put(COLUMN_REUSABLE, flagOf(packaging, GS1Model.PROP_IS_PACKAGING_MARKED_RETURNABLE));
		columns.put(COLUMN_DANGEROUS, flagOf(packaging, GS1Model.PROP_IS_DANGEROUS_SUBSTANCE));
		for (Map.Entry<CiteoProMaterialFamily, Double> weight : packagingCollector.weightsOf(packaging).entrySet()) {
			columns.put(COLUMN_WEIGHT_PREFIX + weight.getKey().name(), weight.getValue());
		}
		columns.put(COLUMN_CODE, codeOf(packaging));
		columns.put(COLUMN_PRODUCTS, productCodesOf(products));
		return columns;
	}

	/**
	 * Gives each formula column its value: the value computed for a {@code dyn_} column, the evaluated
	 * expression for a {@code formula|} column, the Excel formula itself for an {@code excel|} column.
	 */
	private void addFormulaColumns(NodeRef packaging, List<AttributeExtractorStructure> metadataFields, Map<String, Object> item) {
		for (AttributeExtractorStructure field : metadataFields) {
			String fieldName = field.getFieldName();
			if (field.isFormulaField() && !fieldName.startsWith(DYNAMIC_PREFIX)) {
				item.put(fieldName, fieldName.startsWith(FORMULA_PREFIX) ? eval(packaging, packaging, field.getFormula(), item) : field.getFormula());
			}
		}
	}

	private double flagOf(NodeRef packaging, QName property) {
		return Boolean.TRUE.equals(nodeService.getProperty(packaging, property)) ? YES : NO;
	}

	private String productCodesOf(Set<NodeRef> products) {
		List<String> codes = new ArrayList<>();
		for (NodeRef product : products) {
			Serializable code = codeOf(product);
			if (code != null) {
				codes.add(code.toString());
			}
		}
		return String.join(CODE_SEPARATOR, codes);
	}

	/** beCPG code of a node, left empty when the user exporting may not read it. */
	private Serializable codeOf(NodeRef nodeRef) {
		return isReadable(nodeRef) ? nodeService.getProperty(nodeRef, BeCPGModel.PROP_CODE) : null;
	}

	/** Whether the user exporting may read the node: a packaging they may not read is left out of the sheet. */
	private boolean isReadable(NodeRef nodeRef) {
		return permissionService.hasReadPermission(nodeRef) == AccessStatus.ALLOWED;
	}
}
