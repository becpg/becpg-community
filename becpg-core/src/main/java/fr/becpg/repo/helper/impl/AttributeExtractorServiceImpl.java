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
package fr.becpg.repo.helper.impl;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassAttributeDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.ModelDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.i18n.MessageLookup;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.datatype.TypeConverter;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.cmr.tagging.TaggingService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.ISO8601DateFormat;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import fr.becpg.config.format.FormatMode;
import fr.becpg.config.format.PropertyFormats;
import fr.becpg.model.BeCPGModel;
import fr.becpg.model.SecurityModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.dictionary.constraint.DynListConstraint;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.helper.ExcelHelper;
import fr.becpg.repo.helper.JsonFormulaHelper;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.helper.SiteHelper;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.helper.json.JsonHelper;
import fr.becpg.repo.security.SecurityService;

/**
 * <p>
 * AttributeExtractorServiceImpl class.
 * </p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("attributeExtractorService")
public class AttributeExtractorServiceImpl implements AttributeExtractorService {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(AttributeExtractorServiceImpl.class);

	private static final String FIELD_PATH_SEPARATOR = "|";
	private static final String MULTI_VALUE_SEPARATOR = ",";
	private static final String RANGE_SEPARATOR = "..";
	private static final String WILDCARD_OPERATOR = "*";
	private static final String STARTS_WITH_OPERATOR = "^";
	private static final String EXACT_OPERATOR = "=";

	private static final Pattern NUMERIC_PATTERN = Pattern.compile("-?\\d+([.,]\\d+)?");

	private static final String METADATA_DATE = "date";
	private static final String METADATA_DATETIME = "datetime";

	private static final String KEY_DISPLAY_VALUE = "displayValue";
	private static final String KEY_METADATA = "metadata";
	private static final String KEY_VALUE = "value";
	private static final String KEY_VERSION = "version";

	@Autowired
	@Qualifier("mlAwareNodeService")
	protected NodeService mlNodeService;

	@Autowired
	private NodeService nodeService;

	@Autowired
	private EntityDictionaryService entityDictionaryService;

	@Autowired
	private AssociationService associationService;

	@Autowired
	private NamespaceService namespaceService;

	@Autowired
	private TaggingService taggingService;

	@Autowired
	private PermissionService permissionService;

	@Autowired
	private SecurityService securityService;

	@Autowired
	private AttributeExtractorPlugin[] attributeExtractorPlugins;

	@Autowired
	private PersonAttributeExtractorPlugin personAttributeExtractorPlugin;

	@Autowired
	private BeCPGCacheService beCPGCacheService;

	private CommonDataListCallBack commonDataListCallBack = new CommonDataListCallBack();

	private class CommonDataListCallBack implements DataListCallBack {

		@Override
		public List<Map<String, Object>> extractNestedField(NodeRef nodeRef, AttributeExtractorStructure field, FormatMode mode) {
			List<Map<String, Object>> ret = new ArrayList<>();

			if (field.getFieldDef() instanceof AssociationDefinition assocDef) {
				List<NodeRef> assocRefs;
				if (assocDef.isChild()) {
					assocRefs = associationService.getChildAssocs(nodeRef, field.getFieldDef().getName());
				} else {
					assocRefs = associationService.getTargetAssocs(nodeRef, field.getFieldDef().getName());
				}
				for (NodeRef itemNodeRef : assocRefs) {
					addExtracted(itemNodeRef, field, ret, mode);
				}

			} else if ((field.getFieldDef() instanceof PropertyDefinition propDef)
					&& DataTypeDefinition.NODE_REF.equals(propDef.getDataType().getName())) {

				Object value = nodeService.getProperty(nodeRef, field.getFieldDef().getName());
				if (value != null) {
					if (!propDef.isMultiValued()) {

						addExtracted((NodeRef) value, field, ret, mode);
					} else {
						@SuppressWarnings("unchecked")
						List<NodeRef> values = (List<NodeRef>) value;
						for (NodeRef tempValue : values) {
							addExtracted(tempValue, field, ret, mode);
						}

					}
				}

			}
			return ret;
		}

		private void addExtracted(NodeRef itemNodeRef, AttributeExtractorStructure field, List<Map<String, Object>> ret, FormatMode mode) {
			if (permissionService.hasPermission(itemNodeRef, "Read") == AccessStatus.ALLOWED) {
				QName itemType = nodeService.getType(itemNodeRef);
				Map<QName, Serializable> properties = nodeService.getProperties(itemNodeRef);
				ret.add(extractNodeData(itemNodeRef, itemType, properties, field.getChildrens(), mode, null));
			}
		}

	}

	/**
	 * <p>getAttributeExtractorPlugin.</p>
	 *
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @return a AttributeExtractorPlugin object
	 */
	private AttributeExtractorPlugin getAttributeExtractorPlugin(QName type) {

		Map<QName, AttributeExtractorPlugin> pluginsCache = beCPGCacheService.getFromCache(AttributeExtractorService.class.getName(), "PLUGINS_CACHE",
				() -> {
					Map<QName, AttributeExtractorPlugin> ret = new HashMap<>();

					Arrays.sort(attributeExtractorPlugins, (a, b) -> Integer.compare(a.getPriority(), b.getPriority()));

					for (AttributeExtractorPlugin plugin : attributeExtractorPlugins) {
						for (QName plugType : plugin.getMatchingTypes()) {
							ret.put(plugType, plugin);
						}
					}
					return ret;
				});

		return pluginsCache.get(type);
	}

	public class AttributeExtractorFilter {

		Map<String, String> criteriaMap = new HashMap<>();

		public AttributeExtractorFilter(String field, String filter) {
			criteriaMap.put(field, filter);
		}

		public Map<String, String> getCriteriaMap() {
			return criteriaMap;
		}

	}

	public class AttributeExtractorStructure {

		final AttributeExtractorField field;
		boolean isEntityField = false;
		boolean isDataListField = false;
		ClassAttributeDefinition fieldDef;
		List<AttributeExtractorStructure> childrens;
		AttributeExtractorFilter filter;
		Locale locale;
		QName fieldQname;
		QName itemType;
		String formula = null;
		String structureKey;

		public AttributeExtractorStructure(AttributeExtractorField field, ClassAttributeDefinition fieldDef, QName itemType) {
			this.fieldDef = fieldDef;
			this.fieldQname = fieldDef.getName();
			this.field = field;
			this.itemType = itemType;
		}

		public AttributeExtractorStructure(AttributeExtractorField field, ClassAttributeDefinition fieldDef, Locale locale, QName itemType) {
			this(field, fieldDef, itemType);
			this.locale = locale;
		}

		public AttributeExtractorStructure(AttributeExtractorField field, QName fieldQname, ClassAttributeDefinition fieldDef,
				List<AttributeExtractorField> dLFields, QName itemType) {
			this(field, fieldDef, itemType);
			this.childrens = readExtractStructure(fieldQname, dLFields);
		}

		protected AttributeExtractorStructure(AttributeExtractorField field, QName fieldQname, ClassDefinition fieldDef, boolean isEntityField,
				AttributeExtractorFilter filter, List<AttributeExtractorField> dLFields, QName itemType) {
			this(field, fieldQname, new ClassAttributeDefinition() {

				@Override
				public boolean isProtected() {
					return false;
				}

				@Override
				public String getTitle(MessageLookup messageLookup) {
					return fieldDef.getTitle(messageLookup);
				}

				@Override
				public QName getName() {
					return fieldDef.getName();
				}

				@Override
				public ModelDefinition getModel() {
					return fieldDef.getModel();
				}

				@Override
				public String getDescription(MessageLookup messageLookup) {
					return fieldDef.getDescription(messageLookup);
				}
			}, dLFields, itemType);
			this.filter = filter;
			this.isEntityField = isEntityField;
			this.isDataListField = !isEntityField;
		}

		public AttributeExtractorStructure(AttributeExtractorField field, String formula) {
			this.field = field;
			this.formula = formula;
		}
		
		public AttributeExtractorField getField() {
			return field;
		}

		public String getFieldName() {
			return field.getFieldName();
		}

		public String getFieldLabel() {
			return field.getFieldLabel();
		}

		public boolean isEntityField() {
			return isEntityField;
		}

		public boolean isFormulaField() {
			return (formula != null) && !formula.isEmpty();
		}

		public boolean isDataListItems() {
			return isDataListField;
		}

		public boolean isNested() {
			return (childrens != null) && !childrens.isEmpty();
		}

		/**
		 * The fields this structure extracts: itself and, recursively, its children. Two structures
		 * reading the same field but not the same children describe two different extractions.
		 *
		 * @return a {@link java.lang.String} object
		 */
		public String getStructureKey() {
			if (structureKey == null) {
				StringBuilder key = new StringBuilder(getFieldName());

				if (childrens != null) {
					for (AttributeExtractorStructure child : childrens) {
						key.append('|').append(child.getStructureKey());
					}
				}

				structureKey = key.toString();
			}
			return structureKey;
		}

		public ClassAttributeDefinition getFieldDef() {
			return fieldDef;
		}

		public List<AttributeExtractorStructure> getChildrens() {
			return childrens;
		}

		public QName getFieldQname() {
			return fieldQname;
		}

		public QName getItemType() {
			return itemType;
		}

		public String getFormula() {
			return formula;
		}

		public AttributeExtractorFilter getFilter() {
			return filter;
		}

		public Locale getLocale() {
			return locale;
		}

		@Override
		public int hashCode() {
			final int prime = 31;
			int result = 1;
			result = (prime * result) + getOuterType().hashCode();
			result = (prime * result) + ((field == null) ? 0 : field.hashCode());
			return (prime * result) + ((fieldQname == null) ? 0 : fieldQname.hashCode());
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj) {
				return true;
			}
			if ((obj == null) || (getClass() != obj.getClass())) {
				return false;
			}
			AttributeExtractorStructure other = (AttributeExtractorStructure) obj;
			if (!getOuterType().equals(other.getOuterType())) {
				return false;
			}
			if (!Objects.equals(field, other.field)) {
				return false;
			}
			if (!Objects.equals(fieldQname, other.fieldQname)) {
				return false;
			}
			return true;
		}

		@Override
		public String toString() {
			return "AttributeExtractorStructure [field=" + field + ", isEntityField=" + isEntityField + ", fieldDef=" + fieldDef + ", childrens="
					+ childrens + ", filter=" + filter + ", locale=" + locale + ", fieldQname=" + fieldQname + ", itemType=" + itemType + ", formula="
					+ formula + "]";
		}

		private AttributeExtractorServiceImpl getOuterType() {
			return AttributeExtractorServiceImpl.this;
		}

	}

	/** {@inheritDoc} */
	@Override
	public String getStringValue(PropertyDefinition propertyDef, Serializable v, PropertyFormats propertyFormats) {
		return getStringValue(null, propertyDef, v, propertyFormats, true);
	}

	/**
	 * <p>getStringValue.</p>
	 *
	 * @param nodeType a {@link org.alfresco.service.namespace.QName} object
	 * @param propertyDef a {@link org.alfresco.service.cmr.dictionary.PropertyDefinition} object
	 * @param v a {@link java.io.Serializable} object
	 * @param propertyFormats a {@link fr.becpg.config.format.PropertyFormats} object
	 * @param formatData a boolean
	 * @return a {@link java.lang.String} object
	 */
	@SuppressWarnings("unchecked")
	private String getStringValue(QName nodeType, PropertyDefinition propertyDef, Serializable v, PropertyFormats propertyFormats,
			boolean formatData) {

		StringBuilder value = null;

		if ((v == null) || (propertyDef == null)) {
			return null;
		}

		String dataType = propertyDef.getDataType().toString();

		if (dataType.equals(DataTypeDefinition.ASSOC_REF.toString())) {
			return extractPropName((NodeRef) v);
		} else if (dataType.equals(DataTypeDefinition.CATEGORY.toString())) {

			List<NodeRef> categories = (ArrayList<NodeRef>) v;

			for (NodeRef categoryNodeRef : categories) {
				if (value == null) {
					value = new StringBuilder(extractPropName(categoryNodeRef));
				} else {
					value.append(RepoConsts.LABEL_SEPARATOR);
					value.append(extractPropName(categoryNodeRef));
				}
			}

		} else if (dataType.equals(DataTypeDefinition.BOOLEAN.toString())
				|| (dataType.equals(DataTypeDefinition.ANY.toString()) && (v instanceof Boolean || v instanceof ArrayList))) {

			if (v instanceof Boolean boolVal) {
				return TranslateHelper.getTranslatedBoolean(boolVal, propertyFormats.isUseDefaultLocale());
			} else if (v instanceof List) {
				StringBuilder sb = new StringBuilder();
				List<?> values = (List<?>) v;
				for (Object b : values) {
					if (b instanceof Boolean boolItem) {
						if (sb.length() > 0) {
							sb.append(", ");
						}
						sb.append(TranslateHelper.getTranslatedBoolean(boolItem, propertyFormats.isUseDefaultLocale()));
					}
				}
				return sb.toString();
			}

		} else if (dataType.equals(DataTypeDefinition.TEXT.toString())) {

			String constraintName = null;
			DynListConstraint dynListConstraint = null;

			if (!propertyDef.getConstraints().isEmpty()) {

				for (ConstraintDefinition constraint : propertyDef.getConstraints()) {
					boolean found = false;
					if (constraint.getConstraint() instanceof DynListConstraint dynConstraint) {
						dynListConstraint = dynConstraint;
						found = true;

					} else if ("LIST".equals(constraint.getConstraint().getType())) {
						constraintName = entityDictionaryService.toPrefixString(constraint.getRef()).replace(":", "_");
						found = true;
					}
					if (found) {
						break;
					}
				}

			}

			if (propertyDef.isMultiValued()) {
				List<String> values;

				if (v instanceof String) {
					values = Collections.singletonList((String) v);
				} else {
					values = (List<String>) v;
				}

				for (String tempValue : values) {
					if (tempValue != null) {
						if (value != null) {
							value.append(RepoConsts.LABEL_SEPARATOR);
						} else {
							value = new StringBuilder();
						}

						if (dynListConstraint != null) {
							if (!formatData) {
								value.append(tempValue);
							} else {
								value.append(dynListConstraint.getDisplayLabel(tempValue));
							}
						} else {
							if (!formatData) {
								value.append(tempValue);
							} else {

								value.append(constraintName != null
										? TranslateHelper.getConstraint(constraintName, tempValue, propertyFormats.isUseDefaultLocale())
										: tempValue);
							}
						}
					}

				}
			} else if (SecurityModel.PROP_ACL_PROPNAME.equals(propertyDef.getName())) {
				QName aclPropName = QName.createQName(v.toString(), namespaceService);
				ClassAttributeDefinition aclDef = entityDictionaryService.getPropDef(aclPropName);
				if (aclDef != null) {
					return entityDictionaryService.getTitle(aclDef, nodeType);
				} else {
					return v.toString();
				}

			} else {
				if (dynListConstraint != null) {
					return dynListConstraint.getDisplayLabel(v.toString());
				} else {
					return constraintName != null ? TranslateHelper.getConstraint(constraintName, v.toString(), propertyFormats.isUseDefaultLocale())
							: v.toString();
				}
			}

		} else if (dataType.equals(DataTypeDefinition.DATE.toString()) 
                || BeCPGModel.PROP_CM_TO.equals(propertyDef.getName())
                ||  BeCPGModel.PROP_CM_FROM.equals(propertyDef.getName())
                ) {
			return propertyFormats.formatDate(v);
		} else if (dataType.equals(DataTypeDefinition.DATETIME.toString())) {
			return propertyFormats.formatDateTime(v);
		} else if (dataType.equals(DataTypeDefinition.NODE_REF.toString())) {
			if (!propertyDef.isMultiValued()) {
				return extractPropName((NodeRef) v);
			} else {
				List<NodeRef> values = (List<NodeRef>) v;
				if (values != null) {
					for (NodeRef tempValue : values) {
						if (tempValue != null) {
							if (value != null) {
								value.append(RepoConsts.LABEL_SEPARATOR);
							} else {
								value = new StringBuilder();
							}

							value.append(extractPropName(tempValue));
						}
					}
				}
			}

		} else if (dataType.equals(DataTypeDefinition.MLTEXT.toString())) {
			return v.toString();
		} else if (dataType.equals(DataTypeDefinition.DOUBLE.toString()) || dataType.equals(DataTypeDefinition.FLOAT.toString())
				|| (dataType.equals(DataTypeDefinition.ANY.toString()) && ((v instanceof Double) || (v instanceof Float)))) {

			return propertyFormats.formatDecimal(v);

		} else if (dataType.equals(DataTypeDefinition.QNAME.toString())) {

			if (v != null) {
				String ret = I18NUtil
						.getMessage("bcpg_bcpgmodel.type." + entityDictionaryService.toPrefixString((QName) v).replace(":", "_") + ".title");
				if (ret == null) {
					ret = v.toString();
				}
				return ret;

			}
		}

		else {

			TypeConverter converter = new TypeConverter();
			return converter.convert(propertyDef.getDataType(), v).toString();
		}
		return value != null ? value.toString() : null;
	}

	/** {@inheritDoc} */
	@Override
	public String extractPropertyForReport(PropertyDefinition propertyDef, Serializable value, boolean formatData) {
		PropertyFormats propertyFormats = getPropertyFormats(FormatMode.REPORT, false);

		return extractPropertyForReport(propertyDef, value, propertyFormats, formatData);
	}

	/** {@inheritDoc} */
	@Override
	public String extractPropertyForReport(PropertyDefinition propertyDef, Serializable value, PropertyFormats propertyFormats, boolean formatData) {

		if (value != null) {

			if ((value instanceof NodeRef) || (value instanceof String) || (value instanceof List)) {
				if (DataTypeDefinition.ANY.toString().equals(propertyDef.getDataType().toString()) && (value instanceof String)) {
					Object ret = JsonFormulaHelper.cleanCompareJSON((String) value);

					if (ret instanceof Serializable) {
						value = (Serializable) ret;
					} else {
						return "";
					}
				}
				if (propertyDef.getConstraints().isEmpty() || (DataTypeDefinition.TEXT.toString().equals(propertyDef.getDataType().toString()))) {
					if (formatData || (value instanceof NodeRef) || (value instanceof List)) {
						return getStringValue(null, propertyDef, value, propertyFormats, formatData);
					} else {
						return value.toString();
					}
				} else {
					return value.toString();
				}
			} else if (value instanceof Date date) {
				if (formatData) {
					return getStringValue(propertyDef, value, propertyFormats);
				} else {
					return ISO8601DateFormat.format(date);
				}

			} else if (formatData) {
				return getStringValue(propertyDef, value, propertyFormats);
			} else {
				return value.toString();
			}
		} else {
			return "";
		}
	}

	/*
	 * formula| excel| image| entity|
	 *
	 * EXCEL -> bcpg:compoListProduct_bcpg:erpCode, attribute -> bcpg_compoListProduct|bcpg_erpCode
	 *
	 * bcpg:compoList[bcpg:compoListProduct_bcpg:erpCode == "PF1"]|bcpg:compoListQty bcpg:allergenList[bcpg:allergenListAllergen_bcpg:allergenCode == "FX1"]|bcpg:allergenListInVoluntary
	 * bcpg:allergenList[bcpg:allergenListAllergen#bcpg:allergenCode == "FX1"]_bcpg:allergenListInVoluntary bcpg:allergenList[bcpg:allergenListAllergen#bcpg:allergenCode ==
	 * "FX1"]|bcpg:allergenListInVoluntary pack:packMaterialList[pack:pmlMaterial.startsWith("Autres matériaux")] _pack:pmlWeight
	 *
	 * -> bcpg_compoList[bcpg_compoListProduct|bcpg_erpCode=="PF1"]| bcpg_compoListQty
	 *
	 * Field bcpg_nutListMethod -> prop_bcpg_nutListMethod Assoc -> assoc_ dyn_ DataListField bcpg_activityList|bcpg_alType|bcpg_alData|bcpg_alUserId|cm_created -> dt_bcpg_activityList Assocs Field
	 * bcpg_nutListNut|bcpg_nutGDA|bcpg_nutUL|bcpg_nutUnit -> dt_bcpg_nutListNut
	 */
	/** {@inheritDoc} */
	@Override
	public List<AttributeExtractorStructure> readExtractStructure(QName itemType, List<AttributeExtractorField> metadataFields) {

		List<AttributeExtractorStructure> ret = new ArrayList<>();

		int formulaCount = 0;

		for (AttributeExtractorField field : metadataFields) {
			Locale locale = null;

			if (field.isNested()) {
				AttributeExtractorField dlField = field.nextToken();
				if ("entity".equals(dlField.getFieldName()) || "product".equals(dlField.getFieldName()) || "wUsedEntity".equals(dlField.getFieldName())) {
					field = field.nextToken();
					QName fieldQname = QName.createQName(field.getFieldName(), namespaceService);
					final QName mainType = "wUsedEntity".equals(dlField.getFieldName()) ? entityDictionaryService.getTargetType(entityDictionaryService.getDefaultPivotAssoc(itemType)) : itemType;
					if (hasReadAccess(mainType, field.getFieldName())) {
						ClassAttributeDefinition prodDef = entityDictionaryService.getPropDef(fieldQname);
						if (prodDef != null) {
							if ("product".equals(dlField.getFieldName())) {
								ret.add(new AttributeExtractorStructure(field.prefixed("product_"), prodDef, itemType));
							} else if("entity".equals(dlField.getFieldName())) {
								ret.add(new AttributeExtractorStructure(field.prefixed("entity_"), prodDef, itemType));
							} else {
								ret.add(new AttributeExtractorStructure(field.prefixed("wUsedEntity_"), prodDef, mainType));
							}
						}
					}

				} else if ("formula".equals(dlField.getFieldName())) {
					field = field.nextToken();
					ret.add(new AttributeExtractorStructure(new AttributeExtractorField("formula_" + (formulaCount++), field.getFieldLabel()),
							field.getFieldName()));
				} else if ("excel".equals(dlField.getFieldName())) {
					field = field.nextToken();
					ret.add(new AttributeExtractorStructure(new AttributeExtractorField("excel_" + (formulaCount++), field.getFieldLabel()),
							field.getFieldName()));
				} else if ("image".equals(dlField.getFieldName())) {
					field = field.nextToken();
					ret.add(new AttributeExtractorStructure(new AttributeExtractorField("image_" + (formulaCount++), field.getFieldLabel()),
							field.getFieldName()));
				} else {
					List<AttributeExtractorField> dLFields = new ArrayList<>();
					AttributeExtractorFilter dataListFilter = null;
					QName fieldQname = null;
					if (dlField.getFieldName().contains("[")) {
						Matcher maEqual = Pattern.compile("(.*)(\\[(.*)\\s*==\\s*\"(.*)\"\\])").matcher(dlField.getFieldName());
						if (maEqual.matches()) {
							fieldQname = QName.createQName(maEqual.group(1), namespaceService);
							dataListFilter = new AttributeExtractorFilter(maEqual.group(3).replace("#", "|").trim(), maEqual.group(4).trim());
						} else {
							Matcher maStartsWith = Pattern.compile("(.*)(\\[(.*)\\.startsWith\\(\"(.*)\"\\)\\])").matcher(dlField.getFieldName());
							if (maStartsWith.matches()) {
								fieldQname = QName.createQName(maStartsWith.group(1), namespaceService);
								dataListFilter = new AttributeExtractorFilter(maStartsWith.group(3).replace("#", "|").trim(),
										"^" + maStartsWith.group(4).trim());
							} else {
								logger.error("Cannot extract datalist filter: " + dlField);
							}
						}

					} else {
						if (field.hasMoreTokens()) {
							AttributeExtractorField nextToken = field.nextToken();
							if ((MLTextHelper.getSupportedLocalesList() != null)
									&& MLTextHelper.getSupportedLocalesList().contains(nextToken.getFieldName())) {
								locale = MLTextHelper.parseLocale(nextToken.getFieldName());
							} else {
								dLFields.add(nextToken);
							}
						}
						fieldQname = QName.createQName(dlField.getFieldName(), namespaceService);
					}
					while (field.hasMoreTokens()) {
						AttributeExtractorField nextToken = field.nextToken();
						if ((MLTextHelper.getSupportedLocalesList() != null)
								&& MLTextHelper.getSupportedLocalesList().contains(nextToken.getFieldName())) {
							dLFields.set(dLFields.size() - 1, new AttributeExtractorField(
									dLFields.get(dLFields.size() - 1).getFieldName() + "|" + nextToken.getFieldName(), nextToken.getFieldLabel()));
						} else {
							dLFields.add(nextToken);
						}
					}

					// Reset positions for next level
					field.resetPositions();

					if (entityDictionaryService.isSubClass(fieldQname, BeCPGModel.TYPE_ENTITYLIST_ITEM)) {

						ClassDefinition propDef = entityDictionaryService.getClass(fieldQname);

						ret.add(new AttributeExtractorStructure(dlField.prefixed(DT_SUFFIX), fieldQname, propDef, false, dataListFilter, dLFields,
								itemType));

					} else if (entityDictionaryService.isSubClass(fieldQname, BeCPGModel.TYPE_ENTITY_V2)) {

						ClassDefinition propDef = entityDictionaryService.getClass(fieldQname);

						ret.add(new AttributeExtractorStructure(dlField.prefixed(DT_SUFFIX), fieldQname, propDef, true, null, dLFields, itemType));
					} else {

						ClassAttributeDefinition propDef = entityDictionaryService.getPropDef(fieldQname);
						// nested assoc
						if (hasReadAccess(itemType, dlField.getFieldName())) {
							if (isAssoc(propDef)) {
								ret.add(new AttributeExtractorStructure(dlField.prefixed(DT_SUFFIX),
										((AssociationDefinition) propDef).getTargetClass().getName(), propDef, dLFields, itemType));
							} else if ((propDef != null)) {

								if (locale != null) {
									String prefix = AttributeExtractorService.PROP_SUFFIX;
									ret.add(new AttributeExtractorStructure(new AttributeExtractorField(
											prefix + dlField.getFieldName().replaceFirst(":", "_") + "_" + locale.toString(),
											dlField.getFieldLabel()), propDef, locale, itemType));
								} else if ((propDef instanceof PropertyDefinition propDefTyped) && DataTypeDefinition.NODE_REF.equals(propDefTyped.getDataType().getName())) {
									ret.add(new AttributeExtractorStructure(dlField.prefixed(DT_SUFFIX), propDefTyped.getName(),
											propDef, dLFields, itemType));
								}

							}
						}

					}
				}
			} else {

				QName fieldQname = QName.createQName(field.getFieldName(), namespaceService);
				if (hasReadAccess(itemType, field.getFieldName())) {

					ClassAttributeDefinition prodDef = entityDictionaryService.getPropDef(fieldQname);

					if (field.getFieldName().startsWith("dyn_")) {
						ret.add(new AttributeExtractorStructure(field, field.getFieldName()));
					}

					if (prodDef != null) {
						String prefix = AttributeExtractorService.PROP_SUFFIX;
						if (isAssoc(prodDef)) {
							prefix = AttributeExtractorService.ASSOC_SUFFIX;
						}
						ret.add(new AttributeExtractorStructure(field.prefixed(prefix), prodDef, itemType));
					}
				}
			}
		}
		return ret;
	}

	/** {@inheritDoc} */
	@Override
	public Map<String, Object> extractNodeData(NodeRef nodeRef, QName itemType, List<AttributeExtractorField> metadataFields, FormatMode mode) {
		return extractNodeData(nodeRef, itemType, nodeService.getProperties(nodeRef), readExtractStructure(itemType, metadataFields), mode,
				commonDataListCallBack);

	}

	/** {@inheritDoc} */
	@Override
	public Map<String, Object> extractNodeData(NodeRef nodeRef, QName itemType, Map<QName, Serializable> properties,
			List<AttributeExtractorStructure> metadataFields, FormatMode mode, AttributeExtractorService.DataListCallBack callback) {
		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}

		Map<String, Object> ret = HashMap.newHashMap(metadataFields.size());

		int order = 0;

		for (AttributeExtractorStructure field : metadataFields) {
			if (field.isNested()) {
				List<Map<String, Object>> extracted = callback.extractNestedField(nodeRef, field, mode);

				if ((FormatMode.CSV.equals(mode) || FormatMode.XLSX.equals(mode)) && !extracted.isEmpty()) {

					if (extracted.size() > 1) {
						for (Map<String, Object> extractedElt : extracted) {
							for (Map.Entry<String, Object> entry : extractedElt.entrySet()) {
								String key = field.getFieldName() + "_" + entry.getKey();
								if ((entry.getValue() instanceof Number) && ret.containsKey(key) && (ret.get(key) instanceof Number)) {
									Double value = (Double) ret.get(key) + (Double) entry.getValue();
									ret.put(key, value);
								} else if ((entry.getValue() instanceof String) && ret.containsKey(key) && (ret.get(key) instanceof String)) {
									String value = (String) ret.get(key) + "," + (String) entry.getValue();
									ret.put(key, value);
								} else {
									ret.put(key, entry.getValue());
								}
							}
						}

					} else {
						for (Map.Entry<String, Object> entry : extracted.get(0).entrySet()) {
							// Prefix with field name for CSV
							ret.put(field.getFieldName() + "_" + entry.getKey(), entry.getValue());
						}
					}
				} else if (field.isEntityField() && !extracted.isEmpty()) {
					ret.put(field.getFieldName(), extracted.get(0));
				} else {
					ret.put(field.getFieldName(), extracted);
				}
			} else if (!field.isFormulaField()) {
				ret.put(field.getFieldName(), extractNodeData(nodeRef, properties, field.getLocale(), getFieldDef(itemType, field), mode, order++));
			}

		}
		if (logger.isDebugEnabled()&& watch!=null) {
			logger.debug(getClass().getSimpleName() + " extract node data in  " + watch.getTotalTimeSeconds());
		}
		return ret;
	}

	/**
	 * <p>getFieldDef.</p>
	 *
	 * @param itemType a {@link org.alfresco.service.namespace.QName} object
	 * @param field a {@link fr.becpg.repo.helper.impl.AttributeExtractorServiceImpl.AttributeExtractorStructure} object
	 * @return a {@link org.alfresco.service.cmr.dictionary.ClassAttributeDefinition} object
	 */
	private ClassAttributeDefinition getFieldDef(QName itemType, AttributeExtractorStructure field) {

		if (!field.getItemType().equals(itemType)) {
			return entityDictionaryService.findMatchingPropDef(field.getItemType(), itemType, field.getFieldQname());
		}
		return field.getFieldDef();
	}

	/**
	 * <p>isAssoc.</p>
	 *
	 * @param propDef a {@link org.alfresco.service.cmr.dictionary.ClassAttributeDefinition} object
	 * @return a boolean
	 */
	private boolean isAssoc(ClassAttributeDefinition propDef) {
		return propDef instanceof AssociationDefinition;
	}

	/**
	 * <p>extractNodeData.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param properties a {@link java.util.Map} object
	 * @param locale a {@link java.util.Locale} object
	 * @param attribute a {@link org.alfresco.service.cmr.dictionary.ClassAttributeDefinition} object
	 * @param mode a {@link fr.becpg.config.format.FormatMode} object
	 * @param order a int
	 * @return a {@link java.lang.Object} object
	 */
	@SuppressWarnings("unchecked")
	private Object extractNodeData(NodeRef nodeRef, Map<QName, Serializable> properties, Locale locale, ClassAttributeDefinition attribute,
			FormatMode mode, int order) {

		Serializable value;
		String displayName = "";
		QName type;

		// property
		if ((attribute instanceof PropertyDefinition propertyDefinition) && !isPropertyToExtractAsAssoc(attribute)) {

			value = properties.get(attribute.getName());
			if (locale != null) {
				MLText mltext = (MLText) mlNodeService.getProperty(nodeRef, attribute.getName());
				if ((mltext != null) && mltext.containsKey(locale)) {
					displayName = mltext.get(locale);
				} else {
					displayName = "";
				}

			} else {
				displayName = getStringValue(nodeService.getType(nodeRef), propertyDefinition, value, getPropertyFormats(mode, false),
						true);
			}

			if (FormatMode.CSV.equals(mode)) {
				return displayName;
			} else if (FormatMode.XLSX.equals(mode)) {
				if (ExcelHelper.isExcelType(value)) {
					return value;
				} else {
					return displayName;
				}

			} else {
				Map<String, Object> tmp = HashMap.newHashMap(6);

				type = propertyDefinition.getDataType().getName().getPrefixedQName(namespaceService);

				if (FormatMode.SEARCH.equals(mode)) {
					tmp.put("order", order);
					tmp.put("type", type);
					tmp.put("label", entityDictionaryService.getTitle(attribute, nodeService.getType(nodeRef)));
				} else if (type != null) {
					if ((value != null) && type.equals(DataTypeDefinition.NODE_REF)) {
						String metadata = null;
						if (!propertyDefinition.isMultiValued()) {
							metadata = extractMetadata(nodeService.getType((NodeRef) value), (NodeRef) value);
						} else {
							List<NodeRef> values = (List<NodeRef>) value;
							for (NodeRef tempValue : values) {
								if (tempValue != null) {
									if (metadata != null) {
										metadata += ",";
									} else {
										metadata = "";
									}
									metadata += extractMetadata(nodeService.getType(tempValue), tempValue);
								}
							}

						}

						tmp.put(KEY_METADATA, metadata);
					} else {
						tmp.put(KEY_METADATA, extractMetadata(type, nodeRef));
					}
				}

				if ((properties.get(BeCPGModel.PROP_MANUAL_VERSION_LABEL) != null)
						&& !((String) properties.get(BeCPGModel.PROP_MANUAL_VERSION_LABEL)).isBlank()) {
					tmp.put(KEY_VERSION, properties.get(BeCPGModel.PROP_MANUAL_VERSION_LABEL));
				} else if (nodeService.hasAspect(nodeRef, BeCPGModel.ASPECT_COMPOSITE_VERSION)) {
					tmp.put(KEY_VERSION, properties.get(BeCPGModel.PROP_VERSION_LABEL));
				} else if (nodeService.hasAspect(nodeRef, ContentModel.ASPECT_VERSIONABLE)) {
					tmp.put(KEY_VERSION, properties.get(ContentModel.PROP_VERSION_LABEL));
				}
				tmp.put(KEY_DISPLAY_VALUE, displayName);
				tmp.put(KEY_VALUE, JsonHelper.formatValue(value));
				if (DataTypeDefinition.MLTEXT.equals(propertyDefinition.getDataType().getName())) {
					boolean mlTextHasValue = false;
					MLText mltext = value instanceof MLText ml ? ml : (MLText) mlNodeService.getProperty(nodeRef, attribute.getName());
					mlTextHasValue = (mltext != null) && !MLTextHelper.isEmpty(mltext);
					tmp.put("mltextHasValue", mlTextHasValue);
				}

				return tmp;
			}

		}

		if ((attribute instanceof AssociationDefinition) || isPropertyToExtractAsAssoc(attribute)) {// associations

			List<NodeRef> assocRefs = null;
			if (attribute instanceof PropertyDefinition propDefAttr) {
				if (propDefAttr.isMultiValued()) {
					assocRefs = (List<NodeRef>) properties.get(attribute.getName());
				}
			} else if (((AssociationDefinition) attribute).isChild()) {
				assocRefs = associationService.getChildAssocs(nodeRef, attribute.getName());
			} else {
				assocRefs = associationService.getTargetAssocs(nodeRef, attribute.getName());
			}

			if (assocRefs != null) {
				if (FormatMode.SEARCH.equals(mode)) {
					Map<String, Object> tmp = HashMap.newHashMap(5);

					StringBuilder nodeRefs = new StringBuilder();
					for (NodeRef assocNodeRef : assocRefs) {
						if(nodeService.exists(assocNodeRef)) {
							if (!displayName.isEmpty()) {
								displayName += RepoConsts.LABEL_SEPARATOR;
								nodeRefs.append(RepoConsts.LABEL_SEPARATOR);
							}
	
							type = nodeService.getType(assocNodeRef);
							displayName += extractPropName(type, assocNodeRef);
							nodeRefs.append(assocNodeRef.toString());
						} else {
							logger.error("Cache issue assocNodeRef doesn't exist for:"+attribute.getName() );
						}
					}
					tmp.put("order", order);
					tmp.put("label", entityDictionaryService.getTitle(attribute, nodeService.getType(nodeRef)));
					tmp.put("type", "subtype");
					tmp.put(KEY_DISPLAY_VALUE, displayName);
					tmp.put(KEY_VALUE, nodeRefs.toString());
					return tmp;

				} else if (FormatMode.CSV.equals(mode) || FormatMode.XLSX.equals(mode)) {
					StringBuilder ret = new StringBuilder();
					for (NodeRef assocNodeRef : assocRefs) {
						if(nodeService.exists(assocNodeRef)) {
							type = nodeService.getType(assocNodeRef);
							if (ret.length() > 0) {
								ret.append(RepoConsts.LABEL_SEPARATOR);
							}
							ret.append(extractPropName(type, assocNodeRef));
						} else {
						   logger.error("Cache issue assocNodeRef doesn't exist for:"+attribute.getName() );
						}
					}
					return ret.toString();

				} else {
					List<Map<String, Object>> ret = new ArrayList<>(assocRefs.size());
					for (NodeRef assocNodeRef : assocRefs) {
						ret.add(extractCommonNodeData(assocNodeRef));
					}
					return ret;
				}
			}
		}
		return null;
	}

	/**
	 * <p>isPropertyToExtractAsAssoc.</p>
	 *
	 * @param attribute a {@link org.alfresco.service.cmr.dictionary.ClassAttributeDefinition} object
	 * @return a boolean
	 */
	private boolean isPropertyToExtractAsAssoc(ClassAttributeDefinition attribute) {
		return (attribute instanceof PropertyDefinition propDefLocal) && propDefLocal.isMultiValued()
				&& DataTypeDefinition.NODE_REF.equals(propDefLocal.getDataType().getName().getPrefixedQName(namespaceService));
	}

	/** {@inheritDoc} */
	@Override
	public Map<String, Object> extractCommonNodeData(NodeRef nodeRef) {
		Map<String, Object> tmp = HashMap.newHashMap(5);

		QName type = nodeService.getType(nodeRef);

		tmp.put(KEY_METADATA, extractMetadata(type, nodeRef));

		Serializable manualVersionLabel = nodeService.getProperty(nodeRef, BeCPGModel.PROP_MANUAL_VERSION_LABEL);

		if ((manualVersionLabel instanceof String versionStr) && !versionStr.isBlank()) {
			tmp.put(KEY_VERSION, manualVersionLabel);
		} else if (nodeService.hasAspect(nodeRef, BeCPGModel.ASPECT_COMPOSITE_VERSION)) {
			tmp.put(KEY_VERSION, nodeService.getProperty(nodeRef, BeCPGModel.PROP_VERSION_LABEL));
		} else if (nodeService.hasAspect(nodeRef, ContentModel.ASPECT_VERSIONABLE)) {
			tmp.put(KEY_VERSION, nodeService.getProperty(nodeRef, ContentModel.PROP_VERSION_LABEL));
		}

		tmp.put(KEY_DISPLAY_VALUE, extractPropName(type, nodeRef));
		tmp.put(KEY_VALUE, nodeRef.toString());
		tmp.put("siteId", extractSiteId(nodeRef));

		return tmp;
	}

	/** {@inheritDoc} */
	@Override
	public String extractSiteId(NodeRef entityNodeRef) {
		String path = nodeService.getPath(entityNodeRef).toPrefixString(namespaceService);
		return SiteHelper.extractSiteId(path);
	}

	/** {@inheritDoc} */
	@Override
	public String extractPropName(NodeRef v) {
		QName type = nodeService.getType(v);
		return extractPropName(type, v);
	}

	/** {@inheritDoc} */
	@Override
	public String extractPropName(QName type, JSONObject v) {
		AttributeExtractorPlugin plugin = getAttributeExtractorPlugin(type);
		if (plugin != null) {
			return plugin.extractPropName(v);
		}
		return null;
	}

	/** {@inheritDoc} */
	@Override
	public boolean hasAttributeExtractorPlugin(NodeRef nodeRef) {
		QName type = nodeService.getType(nodeRef);
		return getAttributeExtractorPlugin(type) != null;
	}
	
	/** {@inheritDoc} */
	@Override
	public String extractPropName(QName type, NodeRef nodeRef) {
		return extractPropName(type, nodeRef, null);
	}

	/** {@inheritDoc} */
	@Override
	public String extractPropName(QName type, NodeRef nodeRef, String nameFormat) {
		String value;

		if (permissionService.hasReadPermission(nodeRef) == AccessStatus.ALLOWED) {
			AttributeExtractorPlugin plugin = getAttributeExtractorPlugin(type);
			if (plugin != null) {
				value = plugin.extractPropName(type, nodeRef, nameFormat);
			} else {
				value = (String) nodeService.getProperty(nodeRef, ContentModel.PROP_NAME);
			}
		} else {
			value = I18NUtil.getMessage("message.becpg.access.denied");
		}

		return value;
	}

	/** {@inheritDoc} */
	@Override
	public String extractExpr(String format, NodeRef nodeRef) {
		String value;
		if (permissionService.hasReadPermission(nodeRef) == AccessStatus.ALLOWED) {
			value = ((CharactAttributeExtractorPlugin) getAttributeExtractorPlugin(BeCPGModel.TYPE_CHARACT)).extractExpr(nodeRef, format);
		} else {
			value = I18NUtil.getMessage("message.becpg.access.denied");
		}
		return value;
	}

	/** {@inheritDoc} */
	@Override
	public String extractMetadata(QName type, NodeRef nodeRef) {

		AttributeExtractorPlugin plugin = getAttributeExtractorPlugin(type);
		if (plugin != null) {
			return plugin.extractMetadata(type, nodeRef);
		}

		return defaultMetadata(type);
	}

	/** {@inheritDoc} */
	@Override
	public String extractMetadataKey(QName type, NodeRef nodeRef) {

		AttributeExtractorPlugin plugin = getAttributeExtractorPlugin(type);
		if (plugin != null) {
			return plugin.extractMetadataKey(type, nodeRef);
		}

		return defaultMetadata(type);
	}

	/**
	 * <p>defaultMetadata.</p>
	 *
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link java.lang.String} object
	 */
	private String defaultMetadata(QName type) {
		if (type.equals(ContentModel.TYPE_FOLDER)) {
			return "container";
		}
		return entityDictionaryService.toPrefixString(type).split(":")[1];
	}

	/** {@inheritDoc} */
	@Override
	public String[] getTags(NodeRef nodeRef) {
		String[] result;
		List<String> tags = taggingService.getTags(nodeRef);
		if ((tags == null) || tags.isEmpty()) {
			result = new String[0];
		} else {
			result = tags.toArray(new String[tags.size()]);
		}
		return result;
	}

	/**
	 * <p>hasReadAccess.</p>
	 *
	 * @param nodeType a {@link org.alfresco.service.namespace.QName} object
	 * @param propName a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean hasReadAccess(QName nodeType, String propName) {
		return securityService.computeAccessMode(null, nodeType, propName) != SecurityService.NONE_ACCESS;
	}

	/** {@inheritDoc} */
	@Override
	public String getPersonDisplayName(String userId) {
		return personAttributeExtractorPlugin.getPersonDisplayName(userId);
	}

	/** {@inheritDoc} */
	@Override
	public boolean matchCriteria(NodeRef nodeRef, Map<String, String> criteriaMap) {

		if (internalMatchCriteria(nodeRef, criteriaMap)) {
			return true;
		}

		if (attributeExtractorPlugins != null) {
			for (AttributeExtractorPlugin attributeExtractorPlugin : attributeExtractorPlugins) {
				if (attributeExtractorPlugin.matchCriteria(nodeRef, criteriaMap)) {
					return true;
				}
			}
		}

		return false;
	}

	/**
	 * <p>internalMatchCriteria.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param criteriaMap a {@link java.util.Map} object
	 * @return a boolean
	 */
	@SuppressWarnings("unchecked")
	private boolean internalMatchCriteria(NodeRef nodeRef, Map<String, String> criteriaMap) {

		Locale currentLocal = I18NUtil.getLocale();
		Locale currentContentLocal = I18NUtil.getContentLocale();
		try {

			I18NUtil.setLocale((Locale.getDefault()));
			I18NUtil.setContentLocale(null);

			ArrayList<AttributeExtractorField> fields = new ArrayList<>();
			for (String metadataField : criteriaMap.keySet()) {
				AttributeExtractorField field = new AttributeExtractorField(metadataField, null);
				fields.add(field);
			}

			Map<String, Object> comp = extractNodeData(nodeRef, nodeService.getType(nodeRef), fields, FormatMode.JSON);

			/** Criteria:{bcpg:allergenListAllergen|bcpg:allergenCode=FX1}
			 * Extracted:{dt_bcpg_allergenListAllergen=[{prop_bcpg_allergenCode={displayValue=F257,
			 * metadata=text, value=F257}}]}

			 * Criteria:{pack:pmlMaterial=Autres matériaux}
			 * Extracted:{assoc_pack_pmlMaterial=[{displayValue=Autres matériaux -
			 * Bois, siteId=null, metadata=lvValue,
			 * value=workspace://SpacesStore/405f98a1-ebfa-41f0-a3e7-8ac7c7c150ca}]}
			 *
			 */
			
			for (Map.Entry<String, String> critEntry : criteriaMap.entrySet()) {
				String critKey = critEntry.getKey();
				String critValue = critEntry.getValue();
				boolean found = false;

				for (Map.Entry<String, Object> entry : comp.entrySet()) {
					String compKey = entry.getKey().replace(PROP_SUFFIX, "").replace(ASSOC_SUFFIX, "").replace(DT_SUFFIX, "").replace("_", ":");

					if (isCriterionOn(critKey, compKey)) {
						Object tmp = entry.getValue();
						if (tmp != null) {
							List<Map<String, Object>> dataList = new ArrayList<>();
							if (tmp instanceof List) {
								dataList.addAll((List<Map<String, Object>>) tmp);
							} else {
								dataList.add((Map<String, Object>) tmp);
							}

							found = matchCriterion(dataList, compKey, critKey, critValue);
						}
						break;
					}
				}
				if (!found) {
					return false;
				}
			}

			return true;
		} finally {
			I18NUtil.setLocale(currentLocal);
			I18NUtil.setContentLocale(currentContentLocal);
		}
	}

	/**
	 * <p>Matches the data extracted for a field against a criterion.</p>
	 *
	 * The data holds one entry per value of the field, and the criterion matches as soon as one of
	 * them matches. A criterion holding several values - what a filter on a multiple association
	 * sends - matches as soon as one of its values is found: filtering on two plants keeps the
	 * entities made in either of them.
	 *
	 * @param dataList a {@link java.util.List} object
	 * @param compKey a {@link java.lang.String} object
	 * @param critKey a {@link java.lang.String} object
	 * @param critValue a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean matchCriterion(List<Map<String, Object>> dataList, String compKey, String critKey, String critValue) {
		if (matchAnyData(dataList, compKey, critKey, critValue)) {
			return true;
		}

		for (String singleValue : splitMultiValue(critValue)) {
			if (matchAnyData(dataList, compKey, critKey, singleValue)) {
				return true;
			}
		}

		return false;
	}

	/**
	 * <p>Tells whether one of the extracted values matches the criterion.</p>
	 *
	 * @param dataList a {@link java.util.List} object
	 * @param compKey a {@link java.lang.String} object
	 * @param critKey a {@link java.lang.String} object
	 * @param critValue a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean matchAnyData(List<Map<String, Object>> dataList, String compKey, String critKey, String critValue) {
		Map<String, String> criteriaMap = Collections.singletonMap(critKey, critValue);

		for (Map<String, Object> data : dataList) {
			if (matchData(data, compKey, criteriaMap)) {
				return true;
			}
		}

		return false;
	}

	/**
	 * <p>Splits a criterion holding several values, empty when it holds a single one.</p>
	 *
	 * @param critValue a {@link java.lang.String} object
	 * @return a {@link java.util.List} object
	 */
	private List<String> splitMultiValue(String critValue) {
		if ((critValue == null) || !critValue.contains(MULTI_VALUE_SEPARATOR)) {
			return Collections.emptyList();
		}

		List<String> singleValues = new ArrayList<>();

		for (String singleValue : critValue.split(MULTI_VALUE_SEPARATOR)) {
			if (!singleValue.trim().isEmpty()) {
				singleValues.add(singleValue.trim());
			}
		}

		return singleValues;
	}

	/**
	 * <p>Tells whether a criterion applies to an extracted field.</p>
	 *
	 * A criterion targets either the field itself, or a property reached through it: the criterion
	 * <code>bcpg:allergenListAllergen|bcpg:allergenCode</code> is carried by the extracted field
	 * <code>bcpg:allergenListAllergen</code>, whose data {@link #matchData} then walks down.
	 *
	 * @param critKey a {@link java.lang.String} object
	 * @param compKey a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean isCriterionOn(String critKey, String compKey) {
		return critKey.equals(compKey) || critKey.startsWith(compKey + FIELD_PATH_SEPARATOR);
	}

	/**
	 * <p>Tells whether the extracted data of a field matches the criterion carried by critKey.</p>
	 *
	 * @param data a {@link java.util.Map} object
	 * @param critKey a {@link java.lang.String} object
	 * @param criteriaMap a {@link java.util.Map} object
	 * @return a boolean
	 */
	private boolean matchData(Map<String, Object> data, String critKey, Map<String, String> criteriaMap) {
		if ((data == null) || data.isEmpty()) {
			return false;
		}

		if (data.get(KEY_VALUE) == null) {
			return matchNestedData(data, critKey, criteriaMap);
		}

		String compValue = cleanCriterionValue(criteriaMap.get(critKey));

		if (compValue == null) {
			return true;
		}

		String value = data.get(KEY_VALUE).toString().toLowerCase();
		String displayValue = data.get(KEY_DISPLAY_VALUE) != null ? data.get(KEY_DISPLAY_VALUE).toString().toLowerCase() : "";

		if (logger.isTraceEnabled()) {
			logger.trace("Test Match on: " + critKey);
			logger.trace("Test Match : " + value + "/" + displayValue + " - " + compValue);
		}

		return matchValue(value, displayValue, compValue, data);
	}

	/**
	 * <p>Walks down the properties reached through a field, looking for the one the criterion targets.</p>
	 *
	 * @param data a {@link java.util.Map} object
	 * @param critKey a {@link java.lang.String} object
	 * @param criteriaMap a {@link java.util.Map} object
	 * @return a boolean
	 */
	@SuppressWarnings("unchecked")
	private boolean matchNestedData(Map<String, Object> data, String critKey, Map<String, String> criteriaMap) {
		for (Map.Entry<String, Object> propEntry : data.entrySet()) {
			String propKey = propEntry.getKey();
			Object propValue = propEntry.getValue();
			String newCritKey = critKey + FIELD_PATH_SEPARATOR
					+ propKey.replace(PROP_SUFFIX, "").replace(ASSOC_SUFFIX, "").replace(DT_SUFFIX, "").replace("_", ":");

			if (propValue instanceof Map) {
				if (matchData((Map<String, Object>) propValue, newCritKey, criteriaMap)) {
					return true;
				}
			} else if (propValue instanceof List) {
				for (Object item : (List<?>) propValue) {
					if ((item instanceof Map) && matchData((Map<String, Object>) item, newCritKey, criteriaMap)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/**
	 * <p>Normalizes a criterion before comparing it: case, surrounding quotes and escaped spaces.</p>
	 *
	 * @param critValue a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String cleanCriterionValue(String critValue) {
		if (critValue == null) {
			return null;
		}

		String compValue = critValue.toLowerCase();

		if (compValue.startsWith("\"") && compValue.endsWith("\"")) {
			compValue = compValue.replace("\"", "");
		}

		return compValue.replace("\\ ", " ");
	}

	/**
	 * <p>Compares an extracted value with a single criterion, honouring the search operators.</p>
	 *
	 * A value picked in a list comes with a leading <code>=</code> and must be matched exactly: the
	 * partial search a typed value gets would make the state <code>Valid</code> keep
	 * <code>ToValidate</code> too.
	 *
	 * @param value a {@link java.lang.String} object
	 * @param displayValue a {@link java.lang.String} object
	 * @param compValue a {@link java.lang.String} object
	 * @param data a {@link java.util.Map} object
	 * @return a boolean
	 */
	private boolean matchValue(String value, String displayValue, String compValue, Map<String, Object> data) {
		if (compValue.startsWith(EXACT_OPERATOR)) {
			String searchedValue = compValue.substring(EXACT_OPERATOR.length());
			return value.equals(searchedValue) || displayValue.equals(searchedValue);
		}

		if (compValue.contains(WILDCARD_OPERATOR)) {
			String searchedValue = compValue.replace(WILDCARD_OPERATOR, "");
			return value.contains(searchedValue) || displayValue.contains(searchedValue);
		}

		if (compValue.startsWith(STARTS_WITH_OPERATOR)) {
			String searchedValue = compValue.replace(STARTS_WITH_OPERATOR, "");
			return value.startsWith(searchedValue) || displayValue.startsWith(searchedValue);
		}

		if (compValue.contains(RANGE_SEPARATOR)) {
			return matchRange(value, displayValue, compValue);
		}

		if (isDateData(data)) {
			return dateMatches(value, compValue);
		}

		return value.equals(compValue) || value.contains(compValue) || displayValue.equals(compValue);
	}

	/**
	 * <p>Matches a value against the bounds of a range criterion.</p>
	 *
	 * @param value a {@link java.lang.String} object
	 * @param displayValue a {@link java.lang.String} object
	 * @param compValue a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean matchRange(String value, String displayValue, String compValue) {
		String[] bounds = compValue.split(Pattern.quote(RANGE_SEPARATOR));

		if (bounds.length <= 1) {
			return true;
		}

		return isInRange(value, bounds[0], bounds[1]) || isInRange(displayValue, bounds[0], bounds[1]);
	}

	/**
	 * <p>Tells whether a value stands between the bounds of a range.</p>
	 *
	 * Numeric bounds are compared as numbers, so 15 stays out of 1..9; anything else, dates
	 * included, keeps the alphabetical order of the extracted values.
	 *
	 * @param value a {@link java.lang.String} object
	 * @param lowerBound a {@link java.lang.String} object
	 * @param upperBound a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean isInRange(String value, String lowerBound, String upperBound) {
		if (isNumeric(lowerBound) && isNumeric(upperBound)) {
			if (!isNumeric(value)) {
				return false;
			}

			double numericValue = toNumber(value);

			return (numericValue >= toNumber(lowerBound)) && (numericValue <= toNumber(upperBound));
		}

		return (value.compareTo(lowerBound) >= 0) && (value.compareTo(upperBound) <= 0);
	}

	/**
	 * <p>Tells whether a value holds a number.</p>
	 *
	 * @param value a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean isNumeric(String value) {
		return NUMERIC_PATTERN.matcher(value).matches();
	}

	/**
	 * <p>Reads a number written with either decimal separator.</p>
	 *
	 * @param value a {@link java.lang.String} object
	 * @return a double
	 */
	private double toNumber(String value) {
		return Double.parseDouble(value.replace(',', '.'));
	}

	/**
	 * <p>Tells whether extracted data holds a date.</p>
	 *
	 * @param data a {@link java.util.Map} object
	 * @return a boolean
	 */
	private boolean isDateData(Map<String, Object> data) {
		Object metadata = data.get(KEY_METADATA);
		return METADATA_DATE.equals(metadata) || METADATA_DATETIME.equals(metadata);
	}

	/**
	 * <p>dateMatches.</p>
	 *
	 * @param value a {@link java.lang.String} object
	 * @param compValue a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean dateMatches(String value, String compValue) {
		String dateRegex = "^\\d{4}-\\d{2}-\\d{2}$";
		Pattern pattern = Pattern.compile(dateRegex);
		Matcher matcher = pattern.matcher(compValue);
		if (matcher.matches()) {
			return value.startsWith(compValue);
		}
		return false;
	}

	/** {@inheritDoc} */
	@Override
	public PropertyFormats getPropertyFormats(FormatMode mode, boolean useServerLocale) {
		return PropertyFormats.forMode(mode, useServerLocale);
	}
}
