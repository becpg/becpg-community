/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.importer.impl;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.charset.Charset;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.content.encoding.ContentCharsetFinder;
import org.alfresco.repo.model.Repository;
import org.alfresco.repo.node.MLPropertyInterceptor;
import org.alfresco.repo.security.permissions.AccessDeniedException;
import org.alfresco.service.cmr.dictionary.AspectDefinition;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassAttributeDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.dictionary.TypeDefinition;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.ContentWriter;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.MimetypeService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.dom4j.Element;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.io.Resource;
import org.springframework.expression.ParserContext;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.config.mapping.AbstractAttributeMapping;
import fr.becpg.config.mapping.AttributeMapping;
import fr.becpg.config.mapping.FileMapping;
import fr.becpg.config.mapping.FormulaMapping;
import fr.becpg.config.mapping.HierarchyMapping;
import fr.becpg.config.mapping.MappingException;
import fr.becpg.model.BeCPGModel;
import fr.becpg.model.DataListModel;
import fr.becpg.model.GS1Model;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.entity.AutoNumService;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.entity.remote.extractor.RemoteHelper;
import fr.becpg.repo.formulation.spel.SpelFormulaService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.PropertiesHelper;
import fr.becpg.repo.helper.RepoService;
import fr.becpg.repo.hierarchy.HierarchyService;
import fr.becpg.repo.importer.ClassMapping;
import fr.becpg.repo.importer.ImportContext;
import fr.becpg.repo.importer.ImportVisitor;
import fr.becpg.repo.importer.ImporterException;
import fr.becpg.repo.importer.MappingLoader;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.impl.AbstractBeCPGQueryBuilder;

/**
 * Abstract class used to import a node with its attributes and files.
 *
 * @author querephi
 * @version $Id: $Id
 */
public class AbstractImportVisitor implements ImportVisitor, ApplicationContextAware {

	/** Constant <code>CACHE_KEY="cKey%s-%s"</code> */
	protected static final String CACHE_KEY = "cKey%s-%s";

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(AbstractImportVisitor.class);

	protected NodeService nodeService;

	protected EntityDictionaryService entityDictionaryService;

	protected RepoService repoService;

	protected ContentService contentService;

	protected MimetypeService mimetypeService;

	protected NamespaceService namespaceService;

	protected ApplicationContext applicationContext;

	protected EntityListDAO entityListDAO;

	protected AutoNumService autoNumService;

	protected HierarchyService hierarchyService;

	protected Repository repositoryHelper;

	protected AssociationService associationService;
	
	protected PermissionService permissionService;
	
	private SpelFormulaService formulaService;
	
	/**
	 * <p>Setter for the field <code>formulaService</code>.</p>
	 *
	 * @param spelFormulaService a {@link fr.becpg.repo.formulation.spel.SpelFormulaService} object
	 */
	public void setFormulaService(SpelFormulaService spelFormulaService) {
		this.formulaService = spelFormulaService;
	}

	/**
	 * <p>Setter for the field <code>entityListDAO</code>.</p>
	 *
	 * @param entityListDAO a {@link fr.becpg.repo.entity.EntityListDAO} object.
	 */
	public void setEntityListDAO(EntityListDAO entityListDAO) {
		this.entityListDAO = entityListDAO;
	}

	/** {@inheritDoc} */
	@Override
	public void setApplicationContext(ApplicationContext applicationContext) {
		this.applicationContext = applicationContext;
	}

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object.
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>Setter for the field <code>entityDictionaryService</code>.</p>
	 *
	 * @param entityDictionaryService a {@link fr.becpg.repo.entity.EntityDictionaryService} object.
	 */
	public void setEntityDictionaryService(EntityDictionaryService entityDictionaryService) {
		this.entityDictionaryService = entityDictionaryService;
	}

	/**
	 * <p>Setter for the field <code>repoService</code>.</p>
	 *
	 * @param repoService a {@link fr.becpg.repo.helper.RepoService} object.
	 */
	public void setRepoService(RepoService repoService) {
		this.repoService = repoService;
	}

	/**
	 * <p>Setter for the field <code>contentService</code>.</p>
	 *
	 * @param contentService a {@link org.alfresco.service.cmr.repository.ContentService} object.
	 */
	public void setContentService(ContentService contentService) {
		this.contentService = contentService;
	}

	/**
	 * <p>Setter for the field <code>mimetypeService</code>.</p>
	 *
	 * @param mimetypeService a {@link org.alfresco.service.cmr.repository.MimetypeService} object.
	 */
	public void setMimetypeService(MimetypeService mimetypeService) {
		this.mimetypeService = mimetypeService;
	}

	/**
	 * <p>Setter for the field <code>namespaceService</code>.</p>
	 *
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object.
	 */
	public void setNamespaceService(NamespaceService namespaceService) {
		this.namespaceService = namespaceService;
	}

	/**
	 * <p>Setter for the field <code>autoNumService</code>.</p>
	 *
	 * @param autoNumService a {@link fr.becpg.repo.entity.AutoNumService} object.
	 */
	public void setAutoNumService(AutoNumService autoNumService) {
		this.autoNumService = autoNumService;
	}

	/**
	 * <p>Setter for the field <code>hierarchyService</code>.</p>
	 *
	 * @param hierarchyService a {@link fr.becpg.repo.hierarchy.HierarchyService} object.
	 */
	public void setHierarchyService(HierarchyService hierarchyService) {
		this.hierarchyService = hierarchyService;
	}

	/**
	 * <p>Setter for the field <code>repositoryHelper</code>.</p>
	 *
	 * @param repositoryHelper a {@link org.alfresco.repo.model.Repository} object.
	 */
	public void setRepositoryHelper(Repository repositoryHelper) {
		this.repositoryHelper = repositoryHelper;
	}

	/**
	 * <p>Getter for the field <code>associationService</code>.</p>
	 *
	 * @return a {@link fr.becpg.repo.helper.AssociationService} object.
	 */
	public AssociationService getAssociationService() {
		return associationService;
	}

	/**
	 * <p>Setter for the field <code>associationService</code>.</p>
	 *
	 * @param associationService a {@link fr.becpg.repo.helper.AssociationService} object.
	 */
	public void setAssociationService(AssociationService associationService) {
		this.associationService = associationService;
	}
	
	/**
	 * <p>Setter for the field <code>permissionService</code>.</p>
	 *
	 * @param permissionService a {@link org.alfresco.service.cmr.security.PermissionService} object
	 */
	public void setPermissionService(PermissionService permissionService) {
		this.permissionService = permissionService;
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef importNode(ImportContext importContext, List<String> values) throws ParseException, ImporterException {

		logger.debug("ImportNode. type: " + importContext.getType());

		// import properties
		Map<QName, Serializable> properties = getNodePropertiesToImport(importContext, values);
		Map<QName, List<NodeRef>> associationTargets = findAssociationTargets(importContext, values);

		// work around since CodePolicy is asynchronous, so we need to generate
		// code if empty
		String code = (String) properties.get(BeCPGModel.PROP_CODE);
		if ((code != null) && code.isEmpty()) {
			code = autoNumService.getAutoNumValue(importContext.getType(), BeCPGModel.PROP_CODE);
			properties.put(BeCPGModel.PROP_CODE, code);
		}

		NodeRef nodeRef = findNode(importContext, importContext.getType(), properties);

		if (nodeRef == null) {
			String name = getName(importContext.getType(), properties);

			
			QName assocName = ContentModel.ASSOC_CHILDREN;
			if ((name != null) && (name.length() > 0)) {
				assocName = QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, QName.createValidLocalName(PropertiesHelper.cleanName(name)));
			}

			if (importContext.getParentNodeRef() == null) {
				throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_NO_PARENT));
			}

			Map<QName, Serializable> nodeProperties = ImportHelper.cleanProperties(properties);
			keepImportedSortOfRootRow(importContext.getType(), nodeProperties);
			nodeRef = nodeService.createNode(importContext.getParentNodeRef(), ContentModel.ASSOC_CONTAINS, assocName, importContext.getType(),
					nodeProperties).getChildRef();
			
			if (logger.isDebugEnabled()) {
				logger.debug("create node ("+nodeRef+"). Type: " + importContext.getType() + " - Properties: " + properties);
			}
		} else if (importContext.isDoUpdate()) {

			if (!AccessStatus.ALLOWED.equals(permissionService.hasPermission(nodeRef, PermissionService.WRITE_CONTENT))) {
				throw new AccessDeniedException("permissions.err_access_denied");
			}
			
			if (logger.isDebugEnabled()) {
				logger.debug("update node. Properties: " + properties);
			}
			QName currentType = nodeService.getType(nodeRef);
			if (!importContext.getType().equals(currentType) && entityDictionaryService.isSubClass(importContext.getType(), currentType)) {
				nodeService.setType(nodeRef, importContext.getType());
			}

			for (Map.Entry<QName, Serializable> entry : properties.entrySet()) {
				if ((entry.getValue() != null) && ImportHelper.NULL_VALUE.equals(entry.getValue())) {
					nodeService.removeProperty(nodeRef, entry.getKey());
				} else {

					if ((entry.getValue() instanceof MLText)) {
						boolean mlAware = MLPropertyInterceptor.isMLAware();
						try {
							MLPropertyInterceptor.setMLAware(true);
							nodeService.setProperty(nodeRef, entry.getKey(),
									ImportHelper.mergeMLText((MLText) entry.getValue(), (MLText) nodeService.getProperty(nodeRef, entry.getKey())));
						} finally {
							MLPropertyInterceptor.setMLAware(mlAware);
						}
					} else if (ContentModel.PROP_CONTENT.equals(entry.getKey())) {
						
						try (ByteArrayOutputStream baos = new ByteArrayOutputStream(); ObjectOutputStream oos = new ObjectOutputStream(baos)){
							oos.writeObject(entry.getValue());
							InputStream in = new ByteArrayInputStream(baos.toByteArray());
							
							String mimetype = mimetypeService.guessMimetype(entry.getValue() != null ? entry.getValue().toString() : null);
							ContentCharsetFinder charsetFinder = mimetypeService.getContentCharsetFinder();
							Charset charset = charsetFinder.getCharset(in, mimetype);
							String encoding = charset.name();
							
							ContentWriter writer = contentService.getWriter(nodeRef, entry.getKey(), true);
							writer.setEncoding(encoding);
							writer.setMimetype(mimetype);
							writer.putContent(in);
						} catch (IOException e) {
							throw new ImporterException(e.getMessage());
						}

					} else {
						nodeService.setProperty(nodeRef, entry.getKey(), entry.getValue());
					}
				}

			}
		} else {
			logger.info("Update mode is not enabled so no update is done.");
		}

		// import associations
		logger.debug("Import Assocs");
		updateAssociations(nodeRef, associationTargets);

		// import files
		logger.debug("Import Files");
		importFiles(importContext, values, nodeRef);

		logger.debug("Node Imported");

		return nodeRef;
	}

	/**
	 * Keeps the sort imported on a new root row of a hierarchical list (#36836): once its depth level is
	 * set, the sortable list policy leaves the row as imported instead of computing a new sort. A row
	 * with a parent level is still placed under its parent by the policy.
	 *
	 * @param type the type of the imported row
	 * @param properties the properties of the row to create, completed with the root depth level when needed
	 */
	protected void keepImportedSortOfRootRow(QName type, Map<QName, Serializable> properties) {
		if ((properties.get(BeCPGModel.PROP_SORT) != null) && (properties.get(BeCPGModel.PROP_DEPTH_LEVEL) == null)
				&& (properties.get(BeCPGModel.PROP_PARENT_LEVEL) == null) && hasDepthLevelAspect(type)) {
			properties.put(BeCPGModel.PROP_DEPTH_LEVEL, RepoConsts.DEFAULT_LEVEL);
		}
	}

	private boolean hasDepthLevelAspect(QName type) {
		ClassDefinition classDefinition = entityDictionaryService.getClass(type);
		return (classDefinition != null) && classDefinition.getDefaultAspectNames().contains(BeCPGModel.ASPECT_DEPTH_LEVEL);
	}

	/**
	 * <p>getName.</p>
	 *
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @param properties a {@link java.util.Map} object
	 * @return a {@link java.lang.String} object
	 */
	private String getName(QName type, Map<QName, Serializable> properties) {
		String name = null;
		QName propName = RemoteHelper.getPropName(type, entityDictionaryService);
		if (properties.get(propName) != null) {
			if (properties.get(propName) instanceof MLText) {
				name = ((MLText) properties.get(propName)).getDefaultValue();
			} else {
				name = (String) properties.get(propName);
			}
		}
		return name;
	}

	/**
	 * Keeps the translations already read for a multilingual property when another of its columns comes after: every
	 * column flagged with the MLText annotation is read on its own, and the last one used to overwrite the others
	 * (#36417).
	 *
	 * @param currentValue the value read from the previous columns of the property
	 * @param value the value read from the current column
	 * @return the value to keep for the property
	 */
	protected static Serializable mergeImportedValue(Serializable currentValue, Serializable value) {
		if ((currentValue instanceof MLText currentMLText) && (value instanceof MLText mlText)) {
			return ImportHelper.mergeMLText(mlText, currentMLText);
		}
		return value;
	}

	/**
	 * Tells whether a mapped column carries a multilingual text, so that the columns following it may hold its
	 * translations (bcpg:charactName_en_US after a bcpg:charactName key).
	 *
	 * @param attrMapping the mapping of the column
	 * @return true when the column is flagged as a translation or targets a multilingual property
	 */
	private boolean isMLTextColumn(AbstractAttributeMapping attrMapping) {
		if ((attrMapping instanceof AttributeMapping attributeMapping) && attributeMapping.isMLText()) {
			return true;
		}
		return (attrMapping.getAttribute() instanceof PropertyDefinition propertyDefinition)
				&& DataTypeDefinition.MLTEXT.equals(propertyDefinition.getDataType().getName());
	}

	/**
	 * Calculate the properties of the node import
	 *
	 * @param importContext a {@link fr.becpg.repo.importer.ImportContext} object.
	 * @param values a {@link java.util.List} object.
	 * @return a {@link java.util.Map} object.
	 * @throws java.text.ParseException if any.
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	@SuppressWarnings("unchecked")
	protected Map<QName, Serializable> getNodePropertiesToImport(ImportContext importContext, List<String> values)
			throws ParseException, ImporterException {

		Map<QName, Serializable> properties = new HashMap<>();

		for (int z_idx = 0; (z_idx < values.size()) && (z_idx < importContext.getColumns().size()); z_idx++) {

			AbstractAttributeMapping attributeMapping = importContext.getColumns().get(z_idx);

			if ((attributeMapping instanceof AttributeMapping) || (attributeMapping instanceof HierarchyMapping)
					|| (attributeMapping instanceof FormulaMapping)) {
				ClassAttributeDefinition column = attributeMapping.getAttribute();

				if (column instanceof PropertyDefinition) {
					PropertyDefinition propDef = (PropertyDefinition) column;
					Serializable value = null;
					QName dataType = propDef.getDataType().getName();

					if (ImportHelper.NULL_VALUE.equalsIgnoreCase(values.get(z_idx))) {
						value = ImportHelper.NULL_VALUE;
					} else {

						if (dataType.isMatch(DataTypeDefinition.NODE_REF)) {
							if (propDef.isMultiValued()) {
								String[] arrValue = split(values.get(z_idx));

								for (String v : arrValue) {
									if (!v.isEmpty()) {
										NodeRef nodeRef = findPropertyTargetNodeByValue(importContext, propDef, attributeMapping, v, properties);
										if (nodeRef != null) {
											if (value == null) {
												value = new ArrayList<NodeRef>();
											}
											((List<NodeRef>) value).add(nodeRef);
										}
									}
								}

							} else {
								if ((values.get(z_idx) != null) && !values.get(z_idx).isEmpty()) {
									value = findPropertyTargetNodeByValue(importContext, propDef, attributeMapping, values.get(z_idx), properties);
								}
							}
						} else {

							value = ImportHelper.loadPropertyValue(importContext, values, z_idx);

							if ((value instanceof String) && (attributeMapping instanceof FormulaMapping)) {
								value = parseFormula((String) value);
							}

						}

					}

					if (value != null) {
						properties.merge(column.getName(), value, AbstractImportVisitor::mergeImportedValue);
					}
				}
			}

		}

		return properties;
	}

	/**
	 * <p>split.</p>
	 *
	 * @param value a {@link java.lang.String} object
	 * @return an array of {@link java.lang.String} objects
	 */
	private String[] split(String value) {
		String[] ret = null;
		if (value != null) {
			ret = value.replace("\\,", "@ML@").split(RepoConsts.MULTI_VALUES_SEPARATOR);
			for (int i = 0; i < ret.length; i++) {
				ret[i] = ret[i].replace("@ML@", ",");
			}
		}
		return ret;

	}

	/**
	 * <p>parseFormula.</p>
	 *
	 * @param formula a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	private String parseFormula(String formula) throws ImporterException {
		try {
			StandardEvaluationContext context = formulaService.createSpelContext(this);

			return formulaService.parseExpression(formula, new ParserContext() {

				@Override
				public String getExpressionPrefix() {
					return "${";
				}

				@Override
				public String getExpressionSuffix() {
					return "}";
				}

				@Override
				public boolean isTemplate() {
					return true;
				}
			}).getValue(context, String.class);
		} catch (Exception e) {
			logger.error("Cannot parse formula :" + formula, e);
			throw new ImporterException("Cannot parse formula :" + formula, e);
		}
	}

	// DO NOT REMOVED USED in FORMULA
	/**
	 * <p>findCharact.</p>
	 *
	 * @param type a {@link java.lang.String} object.
	 * @param name a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	public String findCharact(String type, String name) {
		NodeRef ret = findCharact(QName.createQName(type, namespaceService), BeCPGModel.PROP_CHARACT_NAME, name);
		if (ret == null) {
			logger.error("Cannot find (" + type + "," + name + ")");
			return null;
		}

		return ret.toString();
	}

	// DO NOT REMOVED USED in FORMULA
	/**
	 * <p>findNut.</p>
	 *
	 * @param nutCode a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	public String findNut(String nutCode) {
		NodeRef ret = findCharact(PLMModel.TYPE_NUT, GS1Model.PROP_NUTRIENT_TYPE_CODE, nutCode);
		if (ret == null) {
			logger.error("Cannot find nut (" + nutCode + ")");
			return null;
		}

		return ret.toString();
	}
	
	// DO NOT REMOVED USED in FORMULA
		/**
		 * <p>findIng.</p>
		 *
		 * @param ingName a {@link java.lang.String} object.
		 * @return a {@link java.lang.String} object.
		 */
		public String findIng(String ingName) {
			NodeRef ret = findCharact(PLMModel.TYPE_ING, BeCPGModel.PROP_CHARACT_NAME, ingName);
			if (ret == null) {
				logger.error("Cannot find ing (" + ingName + ")");
				return null;
			}

			return ret.toString();
		}

	// DO NOT REMOVED USED in FORMULA
	/**
	 * <p>findLabelClaim.</p>
	 *
	 * @param labelClaimCode a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	public String findLabelClaim(String labelClaimCode) {
		NodeRef ret = findCharact(PLMModel.TYPE_LABEL_CLAIM, PLMModel.PROP_LABEL_CLAIM_CODE, labelClaimCode);
		if (ret == null) {
			logger.error("Cannot find labelClaim (" + labelClaimCode + ")");
			return null;
		}

		return ret.toString();
	}

	// DO NOT REMOVED USED in FORMULA
	/**
	 * <p>findAllergen.</p>
	 *
	 * @param allergenCode a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	public String findAllergen(String allergenCode) {
		NodeRef ret = findCharact(PLMModel.TYPE_ALLERGEN, PLMModel.PROP_ALLERGEN_CODE, allergenCode);
		if (ret == null) {
			logger.error("Cannot find allergen (" + allergenCode + ")");
			return null;
		}

		return ret.toString();
	}

	// DO NOT REMOVED USED in FORMULA
	/**
	 * <p>findCharactByProperty.</p>
	 *
	 * @param type a {@link java.lang.String} object.
	 * @param property a {@link java.lang.String} object.
	 * @param name a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	public String findCharactByProperty(String type, String property, String name) {
		NodeRef ret = findCharact(QName.createQName(type, namespaceService), QName.createQName(property, namespaceService), name);
		if (ret == null) {
			logger.error("Cannot find (" + type + "," + name + ")");
			return null;
		}

		return ret.toString();
	}

	/**
	 * <p>findCharact.</p>
	 *
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @param property a {@link org.alfresco.service.namespace.QName} object
	 * @param name a {@link java.lang.String} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef findCharact(QName type, QName property, String name) {
		return ImportHelper.findCharact(type, property, name, nodeService);
	}

	/**
	 * Finds the targets of the association columns of a line, before the line writes anything: a
	 * missing or ambiguous target then fails the line alone. Found after the node was written, it left
	 * that node without its mandatory association, which failed the commit of the whole batch and hid
	 * the error of the line behind an integrity error.
	 *
	 * @param importContext the import context
	 * @param values the values of the line
	 * @return the targets of each association column, an empty list clearing the association
	 * @throws ImporterException if a target is not found, is ambiguous, or a mandatory one is missing
	 */
	protected Map<QName, List<NodeRef>> findAssociationTargets(ImportContext importContext, List<String> values) throws ImporterException {
		Map<QName, List<NodeRef>> associationTargets = new LinkedHashMap<>();
		for (int z_idx = 0; (z_idx < values.size()) && (z_idx < importContext.getColumns().size()); z_idx++) {
			AbstractAttributeMapping attributeMapping = importContext.getColumns().get(z_idx);
			if ((attributeMapping instanceof AttributeMapping columnMapping) && (columnMapping.getAttribute() instanceof AssociationDefinition assocDef)) {
				String value = values.get(z_idx);
				if ((value != null) && !value.isEmpty() && !ImportHelper.NULL_VALUE.equals(value)) {
					associationTargets.put(assocDef.getName(), findColumnTargets(importContext, columnMapping, assocDef, value));
				} else if (value != null) {
					associationTargets.put(assocDef.getName(), new ArrayList<>());
				} else if (assocDef.isTargetMandatory()) {
					throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_GET_ASSOC_TARGET, assocDef.getName(), value));
				}
			}
		}
		return associationTargets;
	}

	private List<NodeRef> findColumnTargets(ImportContext importContext, AttributeMapping columnMapping, AssociationDefinition assocDef, String value)
			throws ImporterException {
		QName targetClass = columnMapping.getTargetClass();
		if (logger.isDebugEnabled()) {
			logger.debug("Find association targets, targetClass: " + targetClass);
		}
		List<NodeRef> targetRefs = findTargetNodesByValue(importContext, assocDef.isTargetMany(),
				targetClass != null ? targetClass : assocDef.getTargetClass().getName(), value, assocDef.getName(), columnMapping.getTargetKey());
		if (targetRefs.isEmpty()) {
			throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_GET_ASSOC_TARGET, assocDef.getName(), value));
		}
		return targetRefs;
	}

	/**
	 * Sets the associations of the node to the targets found for the line.
	 *
	 * @param nodeRef the imported node
	 * @param associationTargets the targets of each association, as found by
	 *            {@link #findAssociationTargets(ImportContext, List)}
	 */
	protected void updateAssociations(NodeRef nodeRef, Map<QName, List<NodeRef>> associationTargets) {
		for (Map.Entry<QName, List<NodeRef>> associationTarget : associationTargets.entrySet()) {
			associationService.update(nodeRef, associationTarget.getKey(), associationTarget.getValue());
		}
	}

	/**
	 * Import the files of the node
	 *
	 * @param importContext a {@link fr.becpg.repo.importer.ImportContext} object.
	 * @param values a {@link java.util.List} object.
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @throws java.text.ParseException if any.
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	protected void importFiles(ImportContext importContext, List<String> values, NodeRef nodeRef) throws ParseException, ImporterException {

		/*
		 * import files
		 *
		 * - get the targetFolder where files will be stored
		 */
		NodeRef targetFolderNodeRef = nodeRef;
		String fileName = "";
		List<String> path = new ArrayList<>();
		for (int z_idx = 0; (z_idx < values.size()) && (z_idx < importContext.getColumns().size()); z_idx++) {

			AbstractAttributeMapping attributeMapping = importContext.getColumns().get(z_idx);

			if (attributeMapping instanceof FileMapping) {

				// look for parent
				FileMapping fileMapping = (FileMapping) attributeMapping;
				QName contentQName = (fileMapping.getAttribute() instanceof PropertyDefinition) ? fileMapping.getAttribute().getName()
						: ContentModel.PROP_CONTENT;

				// do not reload the same folder several times
				if (!path.equals(fileMapping.getPath())) {

					path = fileMapping.getPath();

					if (fileMapping.getPath().size() > 1) {

						fileName = fileMapping.getPath().get(fileMapping.getPath().size() - 1);

						// remove the last path since it is the fileName
						List<String> pathFolders = new ArrayList<>();
						for (int cntPath = 0; cntPath < (fileMapping.getPath().size() - 1); cntPath++) {
							pathFolders.add(fileMapping.getPath().get(cntPath));
						}

						logger.debug("creates folders" + pathFolders);
						targetFolderNodeRef = repoService.getOrCreateFolderByPaths(nodeRef, pathFolders);
					} else {
						targetFolderNodeRef = nodeRef;
					}
				}

				String value = values.get(z_idx);
				NodeRef fileNodeRef = null;

				if ((value != null) && value.startsWith("reg:")) {
					File docsFolder = new File(importContext.getDocsBasePath());

					if ((importContext.getDocsBasePath() != null) && docsFolder.isDirectory()) {

						Collection<File> files = FileUtils.listFiles(docsFolder, null, true);

						for (File file : files) {
							String regexp = value.replace("reg:", "");
							if (Pattern.matches(regexp, file.getName())) {

								logger.debug(file.getName() + " match regexp " + regexp);

							 fileNodeRef = createFile(targetFolderNodeRef, file.getName(), file.getName());
								String mimetype = mimetypeService.guessMimetype(file.getName());
								try (FileInputStream in = new FileInputStream(file);) {

									ContentCharsetFinder charsetFinder = mimetypeService.getContentCharsetFinder();
									Charset charset = charsetFinder.getCharset(in, mimetype);
									String encoding = charset.name();

									ContentWriter writer = contentService.getWriter(fileNodeRef, contentQName, true);
									writer.setMimetype(mimetype);
									writer.setEncoding(encoding);
									writer.putContent(in);
								} catch (IOException e) {
									throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_LOAD_FILE, value));

								}
							}
						}

					} else {
						throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_NO_DOCS_BASE_PATH_SET, value));
					}
				} else if ((value != null) && !value.isEmpty()) {

					// add file content
					if (fileMapping.getAttribute().getName().equals(ContentModel.PROP_CONTENT)) {

						if (value.contains(",")) {
							int count = 0;
							for (String fileNameValue : split(value)) {
								fileNodeRef = importFileContent(fileNameValue, targetFolderNodeRef, fixFileNameExtension(fileName, fileNameValue, count),
										fileMapping.getId() + (count > 0 ? "-" + count : ""));
								count++;
							}

						} else {

							fileNodeRef = importFileContent(value, targetFolderNodeRef, fixFileNameExtension(fileName, value, 0), fileMapping.getId());

						}
					}
					// manage only properties
					else if (fileMapping.getAttribute() instanceof PropertyDefinition) {

						
						if (value.contains(",")) {
							int count = 0;
							for (String fileNameValue : split(value)) {
								fileNodeRef = nodeService.getChildByName(targetFolderNodeRef, ContentModel.ASSOC_CONTAINS, fixFileNameExtension(fileName, fileNameValue, count));
								count++;
								
								if (fileNodeRef != null) {
									
									PropertyDefinition propertyDefinition = (PropertyDefinition) fileMapping.getAttribute();
									
									nodeService.setProperty(fileNodeRef, propertyDefinition.getName(),
											ImportHelper.loadPropertyValue(importContext, values, z_idx));
								}
							}

						} else {

							if(fileNodeRef == null) {
								fileNodeRef = nodeService.getChildByName(targetFolderNodeRef, ContentModel.ASSOC_CONTAINS, fixFileNameExtension(fileName, value, 0));
							}
							if (fileNodeRef != null) {
								
								PropertyDefinition propertyDefinition = (PropertyDefinition) fileMapping.getAttribute();
								
								nodeService.setProperty(fileNodeRef, propertyDefinition.getName(),
										ImportHelper.loadPropertyValue(importContext, values, z_idx));
							}

						}
						

					}
				}
			}
		}
	}

	/**
	 * <p>fixFileNameExtension.</p>
	 *
	 * @param fileName a {@link java.lang.String} object
	 * @param value a {@link java.lang.String} object
	 * @param count a int
	 * @return a {@link java.lang.String} object
	 */
	private String fixFileNameExtension(String fileName, String value, int count) {
		String[] tokens = value.split("\\.(?=[^\\.]+$)");

		if (tokens.length > 1) {
			return fileName.split("\\.(?=[^\\.]+$)")[0] + (count > 0 ? "-" + count : "") + "." + tokens[1];
		}

		return fileName;

	}

	/**
	 * <p>importFileContent.</p>
	 *
	 * @param value a {@link java.lang.String} object
	 * @param targetFolderNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param mappingFileName a {@link java.lang.String} object
	 * @param mappingId a {@link java.lang.String} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	private NodeRef importFileContent(String value, NodeRef targetFolderNodeRef, String mappingFileName, String mappingId) throws ImporterException {
		InputStream in = null;
		try {
			if ((value.startsWith("classpath:") || value.startsWith("file:") || value.startsWith("url:") || value.startsWith("http:") || value.startsWith("https:")
					|| value.startsWith("ftp:"))) {

				try {
					Resource resource = applicationContext.getResource(value);
					in = resource.getInputStream();
				} catch (IOException e) {
					logger.error("No resource found in path " + value, e);
					throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_LOAD_FILE, value));
				}

			} else if (new File(value).exists()) {
				try {
					in = new FileInputStream(value);
				} catch (FileNotFoundException e) {
					throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_LOAD_FILE, value));
				}
			} else {
				logger.error(I18NUtil.getMessage(ImportHelper.MSG_ERROR_FILE_BAD_PREFIX, value));
				throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_FILE_BAD_PREFIX, value));
			}

				// create file if it doesn't exist
				NodeRef fileNodeRef = createFile(targetFolderNodeRef, mappingFileName, mappingId);

				String mimetype = mimetypeService.guessMimetype(value);
				ContentCharsetFinder charsetFinder = mimetypeService.getContentCharsetFinder();
				Charset charset = charsetFinder.getCharset(in, mimetype);
				String encoding = charset.name();

				ContentWriter writer = contentService.getWriter(fileNodeRef, ContentModel.PROP_CONTENT, true);
				writer.setMimetype(mimetype);
				writer.setEncoding(encoding);
				writer.putContent(in);
				
				return fileNodeRef;

		} finally {
			try {
				if (in != null) {
					in.close();
				}
			} catch (final IOException ioe) {
				// ignore
			}
		}

	}

	/**
	 * <p>createFile.</p>
	 *
	 * @param targetFolderNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param fileName a {@link java.lang.String} object
	 * @param localName a {@link java.lang.String} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef createFile(NodeRef targetFolderNodeRef, String fileName, String localName) {
		NodeRef fileNodeRef = nodeService.getChildByName(targetFolderNodeRef, ContentModel.ASSOC_CONTAINS, fileName);
		if (fileNodeRef == null) {
			Map<QName, Serializable> fileProperties = new HashMap<>();
			fileProperties.put(ContentModel.PROP_NAME, fileName);
			fileNodeRef = nodeService.createNode(targetFolderNodeRef, ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, QName.createValidLocalName(localName)), ContentModel.TYPE_CONTENT,
					fileProperties).getChildRef();
		}
		return fileNodeRef;
	}

	/** {@inheritDoc} */
	@Override
	public ImportContext loadClassMapping(Object mapping, ImportContext importContext, MappingLoader mappingLoader) throws MappingException {

		return mappingLoader.loadClassMapping(mapping, importContext);
	}

	/** {@inheritDoc} */
	@Override
	public ImportContext loadMappingColumns(Element mappingElt, List<String> columns, ImportContext importContext) throws MappingException {

		ClassMapping classMapping = importContext.getClassMappings().get(importContext.getType());
		
		// check COLUMNS respects the mapping and the class attributes
		List<AbstractAttributeMapping> columnsAttributeMapping = new ArrayList<>();
		List<String> unknownColumns = new ArrayList<>();
		boolean isMLPropertyDef = false;
		for (String column : columns) {

			boolean isAttributeMapped = false;
			String columnId = column;

			if (classMapping != null) {
				// columns
				for (AbstractAttributeMapping attrMapping : classMapping.getColumns()) {
					if (attrMapping.getId().equals(columnId)) {
						logger.debug("Find matching attribute mapping columnId : " + columnId);
						columnsAttributeMapping.add(attrMapping);
						isAttributeMapped = true;
						isMLPropertyDef = isMLTextColumn(attrMapping);
						break;
					}
				}
			}

			// columnId not mapped, is it a property or an association ?
			if (!isAttributeMapped) {
				QName qName;
				if (columnId.indexOf(QName.NAMESPACE_BEGIN) != -1) {
					qName = QName.createQName(columnId);
				} else {
					qName = QName.createQName(columnId, namespaceService);
				}

				PropertyDefinition propertyDefinition = entityDictionaryService.getProperty(qName);

				if (propertyDefinition != null) {
					logger.debug("Create mapping column for property, id: " + columnId + " - name: " + propertyDefinition.getName());
					AbstractAttributeMapping attributeMapping = new AttributeMapping(columnId, propertyDefinition);
					columnsAttributeMapping.add(attributeMapping);

					// MLText : we store that we got an MLText Property, so the
					// next COLUMNS may be propertyName_Locale
					// (bcpg:ingMLName_en)
					// so they won't be defined in the dictionary
					if (propertyDefinition.getDataType().toString().equals(DataTypeDefinition.MLTEXT.toString())) {
						isMLPropertyDef = true;
					} else {
						isMLPropertyDef = false;
					}
				} else {
					AssociationDefinition assocDefinition = entityDictionaryService.getAssociation(qName);
					if (assocDefinition != null) {
						logger.debug("Create mapping column for assoc, id: " + columnId + " - name: " + assocDefinition.getName());
						AbstractAttributeMapping attributeMapping = new AttributeMapping(columnId, assocDefinition);
						columnsAttributeMapping.add(attributeMapping);
					} else if (isMLPropertyDef) {
						// not defined in dictionary but, it is an mltext
						logger.debug("Create mapping column for MLText translation, id: " + columnId);
						columnsAttributeMapping.add(new AttributeMapping(columnId, null));
					} else {
						unknownColumns.add(columnId);
					}
				}
			}
		}

		if (!unknownColumns.isEmpty()) {

			// calculate mappedColumns
			List<String> mappedColumns = new ArrayList<>();
			if (classMapping != null) {
				for (AbstractAttributeMapping attrMapping : classMapping.getColumns()) {
					mappedColumns.add(attrMapping.getId());
				}
			}

			String error = I18NUtil.getMessage(ImportHelper.MSG_ERROR_COLUMNS_DO_NOT_RESPECT_MAPPING, importContext.getType(), (classMapping != null),
					unknownColumns, mappedColumns);
			logger.error(error);
			throw new MappingException(error);
		}

		importContext.setColumns(columnsAttributeMapping);

		if (logger.isTraceEnabled()) {
			logger.trace("importContext.getColumns() " + columnsAttributeMapping.size() + " / "+ importContext.getColumns().size() + importContext.getColumns().toString());
		}

		return importContext;
	}

	/**
	 * Check if the node exists, according to : - keys or code - Path and name.
	 *
	 * @param importContext
	 *            the import context
	 * @param type
	 *            the type
	 * @param properties
	 *            the properties
	 * @return the node ref
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	protected NodeRef findNode(ImportContext importContext, QName type, Map<QName, Serializable> properties) throws ImporterException {

		NodeRef nodeRef = findNodeByKeyOrCode(importContext, null, type, properties, null, true);

		if (nodeRef == null) {

			String name = (String) properties.get(ContentModel.PROP_NAME);
			if ((name != null) && !name.isEmpty()) {
				if (importContext.getParentNodeRef() == null) {
					throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_NO_PARENT));
				}
				// look in import folder
				nodeRef = nodeService.getChildByName(importContext.getParentNodeRef(), ContentModel.ASSOC_CONTAINS, name);
			} else if (!entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_LINKED_VALUE)
					&& !entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_LIST_VALUE)
					&& !entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_CHARACT)) {

				throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_GET_OR_CREATE_NODEREF));
			}
		}

		return nodeRef;
	}

	/**
	 * find the node by key properties, according to : - nodeColumnKey - code.
	 *
	 * @param importContext a {@link fr.becpg.repo.importer.ImportContext} object.
	 * @param propDef a {@link org.alfresco.service.cmr.dictionary.PropertyDefinition} object.
	 * @param type a {@link org.alfresco.service.namespace.QName} object.
	 * @param properties a {@link java.util.Map} object.
	 * @param parentRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 * @param useContextPath a boolean
	 */
	protected NodeRef findNodeByKeyOrCode(ImportContext importContext, PropertyDefinition propDef, QName type, Map<QName, Serializable> properties,
			NodeRef parentRef, boolean useContextPath) throws ImporterException {

		NodeRef nodeRef = null;

		ClassMapping classMapping = importContext.getClassMappings().get(type);

		BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery().ofType(type);

		boolean doQuery = false;
		boolean hasParent = false;

		// nodeColumnKeys
		if ((classMapping != null) && !classMapping.getNodeColumnKeys().isEmpty()) {
			
			Set<QName> nullAttributes = new HashSet<>();

			for (QName attribute : classMapping.getNodeColumnKeys()) {

				if (logger.isDebugEnabled()) {
					logger.debug("attribute: " + attribute + " value: " + properties.get(attribute));
				}

				if (ContentModel.ASSOC_CONTAINS.isMatch(attribute) || BeCPGModel.PROP_LV_VALUE.isMatch(attribute)  || BeCPGModel.PROP_LV_CODE.isMatch(attribute)
						|| BeCPGModel.PROP_LKV_VALUE.isMatch(attribute)) {

					if (parentRef == null && useContextPath) {
						// query by path
						NodeRef folderNodeRef = BeCPGQueryBuilder.createQuery().selectNodeByPath(repositoryHelper.getCompanyHome(),
								AbstractBeCPGQueryBuilder.encodePath(importContext.getPath()));
						if(folderNodeRef == null) {
							logger.warn("No folder found for :"+importContext.getPath());
						} else if(!hasParent){
							queryBuilder.parent(folderNodeRef);
							hasParent = true;
						}
					}

					if (BeCPGModel.PROP_LV_VALUE.isMatch(attribute) || BeCPGModel.PROP_LKV_VALUE.isMatch(attribute) || BeCPGModel.PROP_LV_CODE.isMatch(attribute)) {
						if ( (properties.get(attribute) instanceof MLText)) {
							queryBuilder.andPropEquals(attribute, ((MLText) properties.get(attribute)).getDefaultValue());
						} else if (properties.get(attribute) != null) {
							queryBuilder.andPropEquals(attribute, properties.get(attribute).toString());
						} else {
							logger.debug("Value of NodeColumnKey " + attribute + " is null (or it is not a property).");
						}
					}

					doQuery = true;
				} else if (properties.get(attribute) != null) {

					String value = null;
					if (properties.get(attribute) instanceof MLText) {
						value = ((MLText) properties.get(attribute)).getDefaultValue();
					} else {
						value = properties.get(attribute).toString();
					}

					if (ImportHelper.NULL_VALUE.equals(value)) {
						if (attribute.equals(BeCPGModel.PROP_PARENT_LEVEL)) {
							queryBuilder.andPropEquals(BeCPGModel.PROP_DEPTH_LEVEL, Integer.toString(RepoConsts.DEFAULT_LEVEL));
						} else {
							throw new ImporterException("NodeColumnKey cannot be null. NodeColumnKey: " + attribute);
						}
					} else if ((properties.get(attribute) != null) && NodeRef.isNodeRef(value) && (classMapping.getNodeColumnKeys().size() == 1)) {
						return new NodeRef(value);
					} else {
						queryBuilder.andPropEquals(attribute, value);
					}
					doQuery = true;
				} else {
					nullAttributes.add(attribute);
				}
			}
			
			 if (!doQuery && !nullAttributes.isEmpty()) {
				logger.warn("Value of NodeColumnKeys " + nullAttributes.toString() + " is null (or it is not a property). For "+ type);
			}

		} else {
			logger.debug("No key is define for type: " + type);

			// look for codeAspect
			if ((entityDictionaryService.getType(type) != null) && (entityDictionaryService.getType(type).getDefaultAspects() != null)) {
				for (AspectDefinition aspectDef : entityDictionaryService.getType(type).getDefaultAspects()) {
					if (aspectDef.getName().equals(BeCPGModel.ASPECT_CODE) && (properties.get(BeCPGModel.PROP_CODE) != null)) {
						if (NodeRef.isNodeRef(properties.get(BeCPGModel.PROP_CODE).toString())) {
							return new NodeRef(properties.get(BeCPGModel.PROP_CODE).toString());
						} else {
							queryBuilder.andPropEquals(BeCPGModel.PROP_CODE, (String) properties.get(BeCPGModel.PROP_CODE));
							doQuery = true;
							break;
						}
					}
				}
			}

			QName propName = RemoteHelper.getPropName(type, entityDictionaryService);

			// look by name
			if (!doQuery && !entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_ENTITY_V2) && (properties.get(propName) != null)) {

				String name = getName(type, properties);

				if (NodeRef.isNodeRef(name)) {
					return new NodeRef(name);
				} else {
					queryBuilder.andPropEquals(propName, name);
					// #3433 by default look by path or provide mapping
					if (ContentModel.PROP_NAME.equals(propName) && !((propDef != null) && BeCPGModel.PROP_PARENT_LEVEL.equals(propDef.getName()))) {
						queryBuilder.parent(importContext.getParentNodeRef());
						hasParent = true;
					}
					doQuery = true;
				}
			} else if ((properties.get(ContentModel.PROP_NAME) != null) && NodeRef.isNodeRef(properties.get(ContentModel.PROP_NAME).toString())) {
				return new NodeRef(properties.get(ContentModel.PROP_NAME).toString());
			}

			if (!doQuery) {
				logger.warn("No keys defined in mapping, neither code property. Type: " + type + " Properties: " + properties);
			}
		}

		if (doQuery) {

			// #3433
			if (!hasParent && entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_ENTITYLIST_ITEM) && (propDef != null)
					&& BeCPGModel.PROP_PARENT_LEVEL.equals(propDef.getName())) {
				queryBuilder.parent(importContext.getParentNodeRef());
			} else if (parentRef != null && ! hasParent) {
				queryBuilder.inParent(parentRef);
			} else if (!hasParent && isImportedRowLookup(importContext, type, useContextPath) && isDataList(importContext.getParentNodeRef())) {
				// #36836 rows imported into a data list must never update the rows of another list of the same type
				queryBuilder.parent(importContext.getParentNodeRef());
			}
			if(logger.isDebugEnabled()) {
				logger.debug("findNodeByKeyOrCode: " + queryBuilder.toString());
			}

			return findImportCandidate(queryBuilder, isImportedRowLookup(importContext, type, useContextPath) ? type : null);

		}

		return nodeRef;
	}

	/**
	 * Tells whether the lookup is for the node the import line creates or updates, as opposed to a
	 * target or the parent entity of an entity list item.
	 *
	 * @param importContext the import context
	 * @param type the type looked up
	 * @param useContextPath whether the lookup may use the PATH of the import
	 * @return true when the lookup is for the imported row itself
	 */
	private boolean isImportedRowLookup(ImportContext importContext, QName type, boolean useContextPath) {
		return useContextPath && type.equals(importContext.getType());
	}

	/**
	 * @param folderNodeRef the folder given by the PATH of the import, may be null
	 * @return true when the folder is a data list
	 */
	private boolean isDataList(NodeRef folderNodeRef) {
		return (folderNodeRef != null) && DataListModel.TYPE_DATALIST.equals(nodeService.getType(folderNodeRef));
	}

	/**
	 * Returns the first node matching the query, versions and templates excluded. When the lookup is
	 * for the imported row, a key matching several nodes is rejected instead of silently updating the
	 * first one; working copies and branches are not counted since they may share the key of the
	 * entity they come from.
	 *
	 * @param queryBuilder the query on the key of the line
	 * @param importedRowType the type of the imported row, or null when several matching nodes are allowed
	 * @return the matching node, or null when none matches
	 * @throws ImporterException if the key is ambiguous
	 */
	private NodeRef findImportCandidate(BeCPGQueryBuilder queryBuilder, QName importedRowType) throws ImporterException {
		NodeRef candidate = null;
		int mainNodeCount = 0;
		for (NodeRef tmpNodeRef : queryBuilder.inDB().ftsLanguage().list()) {
			if (!nodeService.hasAspect(tmpNodeRef, BeCPGModel.ASPECT_COMPOSITE_VERSION)
					&& !nodeService.hasAspect(tmpNodeRef, BeCPGModel.ASPECT_ENTITY_TPL)) {
				if (candidate == null) {
					candidate = tmpNodeRef;
				}
				if (importedRowType == null) {
					return candidate;
				}
				if (isMainNode(tmpNodeRef) && (++mainNodeCount > 1)) {
					throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_AMBIGUOUS_KEY,
							importedRowType.toPrefixString(namespaceService), queryBuilder.toString()));
				}
			}
		}
		return candidate;
	}

	/**
	 * @param nodeRef a node matching the key of the line
	 * @return true when the node is neither a working copy nor a branch
	 */
	private boolean isMainNode(NodeRef nodeRef) {
		return !nodeService.hasAspect(nodeRef, ContentModel.ASPECT_WORKING_COPY) && !nodeService.hasAspect(nodeRef, BeCPGModel.ASPECT_ENTITY_BRANCH);
	}

	/**
	 * find the nodes by value (multi-value or single value)
	 *
	 * @param importContext a {@link fr.becpg.repo.importer.ImportContext} object.
	 * @param isTargetMany a boolean.
	 * @param targetClass a {@link org.alfresco.service.namespace.QName} object.
	 * @param value a {@link java.lang.String} object.
	 * @param assoc a {@link org.alfresco.service.namespace.QName} object.
	 * @return a {@link java.util.List} object.
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	protected List<NodeRef> findTargetNodesByValue(ImportContext importContext, boolean isTargetMany, QName targetClass, String value, QName assoc)
			throws ImporterException {
		return findTargetNodesByValue(importContext, isTargetMany, targetClass, value, assoc, null);
	}

	/**
	 * <p>findTargetNodesByValue.</p>
	 *
	 * @param importContext a {@link fr.becpg.repo.importer.ImportContext} object
	 * @param isTargetMany a boolean
	 * @param targetClass a {@link org.alfresco.service.namespace.QName} object
	 * @param value a {@link java.lang.String} object
	 * @param assoc a {@link org.alfresco.service.namespace.QName} object
	 * @param assocKey a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link java.util.List} object
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	protected List<NodeRef> findTargetNodesByValue(ImportContext importContext, boolean isTargetMany, QName targetClass, String value, QName assoc,
			QName assocKey)
			throws ImporterException {

		List<NodeRef> targetRefs = new ArrayList<>();

		if (!value.isEmpty()) {

			if (isTargetMany) {
				String[] arrValue = split(value);

				for (String v : arrValue) {
					if (!v.isEmpty()) {
						NodeRef targetNodeRef = findTargetNodeByValue(importContext, null, targetClass, v, assoc, assocKey);
						if (targetNodeRef != null) {
							targetRefs.add(targetNodeRef);
						}
					}
				}
			} else {
				NodeRef targetNodeRef = findTargetNodeByValue(importContext, null, targetClass, value, assoc, assocKey);
				if (targetNodeRef != null) {
					targetRefs.add(targetNodeRef);
				}
			}
		}

		if (logger.isDebugEnabled()) {
			logger.debug("assoc, targetClass: " + targetClass + " - value: " + value + "- targetRefs: " + targetRefs);
		}

		return targetRefs;
	}

	/**
	 * Find the target node according to the property (no target type associated
	 * to a property of type nodeRef
	 *
	 * @param importContext a {@link fr.becpg.repo.importer.ImportContext} object.
	 * @param propDef a {@link org.alfresco.service.cmr.dictionary.PropertyDefinition} object.
	 * @param attributeMapping a {@link fr.becpg.config.mapping.AbstractAttributeMapping} object.
	 * @param value a {@link java.lang.String} object.
	 * @param properties a {@link java.util.Map} object.
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	protected NodeRef findPropertyTargetNodeByValue(ImportContext importContext, PropertyDefinition propDef,
			AbstractAttributeMapping attributeMapping, String value, Map<QName, Serializable> properties) throws ImporterException {

		if (attributeMapping instanceof HierarchyMapping) {

			String path = importContext.getPath();
			if ((((HierarchyMapping) attributeMapping).getPath() != null) && !((HierarchyMapping) attributeMapping).getPath().isEmpty()) {
				path = ((HierarchyMapping) attributeMapping).getPath();
			}
			
			QName key = null;
			if( ((HierarchyMapping) attributeMapping).getKey()!=null) {
				key =  QName.createQName( ((HierarchyMapping) attributeMapping).getKey(), namespaceService);
			}

			logger.debug("Case hierarchy mapping");
			NodeRef hierarchyNodeRef;
			if ((((HierarchyMapping) attributeMapping).getParentLevelColumn() != null)
					&& !((HierarchyMapping) attributeMapping).getParentLevelColumn().isEmpty()) {
				NodeRef parentHierachyNodeRef = (NodeRef) properties
						.get(QName.createQName(((HierarchyMapping) attributeMapping).getParentLevelColumn(), namespaceService));
			
				if (parentHierachyNodeRef != null) {
					hierarchyNodeRef = hierarchyService.getHierarchyByPath(path, parentHierachyNodeRef, key , value);
				} else {
					if (logger.isDebugEnabled()) {
						logger.debug("No parent for column " + attributeMapping.getId() + " prop "
								+ ((HierarchyMapping) attributeMapping).getParentLevelColumn());
					}
					throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_GET_ASSOC_TARGET, propDef.getName(), value));
				}
			} else {
				
				hierarchyNodeRef = hierarchyService.getHierarchyByPath(path, null, key , value);
				
				if (logger.isDebugEnabled()) {
					logger.debug("Look for hierarchy " + value + " at path " + path+ " for attribute : "+ attributeMapping.getId()+" "+hierarchyNodeRef  );
				}
			}

			if (hierarchyNodeRef != null) {

				return hierarchyNodeRef;
			} else {
				logger.error("No hierarchy found in path " + importContext.getPath() + " with value " + value);
				throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_GET_ASSOC_TARGET, propDef.getName(), value));
			}
		}

		QName targetClass = propDef.getDataType().getName();
		if ((attributeMapping instanceof AttributeMapping) && (((AttributeMapping) attributeMapping).getTargetClass() != null)) {
			targetClass = ((AttributeMapping) attributeMapping).getTargetClass();
		} else if ( BeCPGModel.PROP_PARENT_LEVEL.equals(propDef.getName())) {
			targetClass = importContext.getType();
		}
		return findTargetNodeByValue(importContext, propDef, targetClass, value, null);

	}

	/**
	 * find the node by value, according to : - nodeColumnKey, take the first -
	 * - code
	 *
	 * @param importContext a {@link fr.becpg.repo.importer.ImportContext} object.
	 * @param propDef a {@link org.alfresco.service.cmr.dictionary.PropertyDefinition} object.
	 * @param type a {@link org.alfresco.service.namespace.QName} object.
	 * @param value a {@link java.lang.String} object.
	 * @param assoc a {@link org.alfresco.service.namespace.QName} object.
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	protected NodeRef findTargetNodeByValue(ImportContext importContext, PropertyDefinition propDef, QName type, String value, QName assoc)
			throws ImporterException {
		return findTargetNodeByValue(importContext, propDef, type, value, assoc, null);
	}

	/**
	 * <p>findTargetNodeByValue.</p>
	 *
	 * @param importContext a {@link fr.becpg.repo.importer.ImportContext} object
	 * @param propDef a {@link org.alfresco.service.cmr.dictionary.PropertyDefinition} object
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @param value a {@link java.lang.String} object
	 * @param assoc a {@link org.alfresco.service.namespace.QName} object
	 * @param assocKey a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @throws fr.becpg.repo.importer.ImporterException if any.
	 */
	protected NodeRef findTargetNodeByValue(ImportContext importContext, PropertyDefinition propDef, QName type, String value, QName assoc, QName assocKey)
			throws ImporterException {
		NodeRef nodeRef = null;
		String assocPath = null;

		ClassMapping classMapping = importContext.getClassMappings().get(type);

		if (classMapping != null) {
			if (assoc != null) {
				assocPath = classMapping.getPaths().get(assoc);
			} else if(propDef!=null) {
				assocPath = classMapping.getPaths().get(propDef.getName());
			}
		}
		
		// look in the cache
		String key = String.format(CACHE_KEY, type, value);
		key = StringUtils.isEmpty(assocPath) ? key : key + assocPath;
		key = assocKey == null ? key : key + assocKey;
		// a labeling group belongs to the imported entity or its template: never reuse the group found for another entity
		key = PLMModel.ASSOC_ILL_GRP.equals(assoc) ? key + importContext.getEntityNodeRef() : key;

		if (importContext.getCacheNodes().containsKey(key)) {
			nodeRef = importContext.getCacheNodes().get(key);
		} else {

			TargetLookup lookup = new TargetLookup(propDef, type, value, classMapping, assocKey);
			nodeRef = findTargetNodeInParent(importContext, lookup, findTargetParent(importContext, classMapping, assoc, assocPath));

			if ((nodeRef == null) && isEntityLabelingGroup(assoc, assocPath)) {
				nodeRef = findTargetNodeInTemplateLabelingList(importContext, lookup);
			}

			if (nodeRef == null) {
				logger.error(I18NUtil.getMessage(ImportHelper.MSG_ERROR_TARGET_ASSOC_NOT_FOUND, getTypeTitle(type), value));
				throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_TARGET_ASSOC_NOT_FOUND, getTypeTitle(type), value));
			}

			// add in the cache
			importContext.getCacheNodes().put(key, nodeRef);
		}

		return nodeRef;
	}

	/**
	 * Gives the folder the target of an association must be looked for in: the path declared on the
	 * association, or the labeling group list of the imported entity.
	 *
	 * @param importContext the import context
	 * @param classMapping the mapping of the target type, may be null
	 * @param assoc the association, may be null
	 * @param assocPath the path declared on the association, may be empty
	 * @return the folder to look in, or null to look in the whole repository
	 */
	private NodeRef findTargetParent(ImportContext importContext, ClassMapping classMapping, QName assoc, String assocPath) {
		if ((classMapping != null) && StringUtils.isNotEmpty(assocPath)) {
			return BeCPGQueryBuilder.createQuery().selectNodeByPath(repositoryHelper.getCompanyHome(), AbstractBeCPGQueryBuilder.encodePath(assocPath));
		}
		if (PLMModel.ASSOC_ILL_GRP.equals(assoc)) {
			// without an explicit path the group is looked for in the labeling list of the entity first, so that a group of another entity is never linked
			NodeRef parentRef = findLabelingList(importContext.getEntityNodeRef());
			if (logger.isDebugEnabled()) {
				logger.debug("Find parent ref for assoc bcpg:illGrp: " + parentRef);
			}
			return parentRef;
		}
		return null;
	}

	/**
	 * Looks a target up in one folder, by the explicit key of the column or by the key of its type.
	 *
	 * @param importContext the import context
	 * @param lookup what identifies the target
	 * @param parentRef the folder to look in, or null to look in the whole repository
	 * @return the target, or null when none matches
	 * @throws ImporterException if several nodes match an explicit key
	 */
	private NodeRef findTargetNodeInParent(ImportContext importContext, TargetLookup lookup, NodeRef parentRef) throws ImporterException {
		if (lookup.assocKey != null) {
			return findTargetNodeByExplicitKey(lookup.type, lookup.assocKey, lookup.value, parentRef);
		}
		return findNodeByKeyOrCode(importContext, lookup.propDef, lookup.type,
				buildTargetKeyProperties(lookup.classMapping, lookup.type, lookup.value), parentRef, false);
	}

	/**
	 * Tells whether the column is a labeling group looked up without an explicit path, which may
	 * then be defined on the template of the entity (group mode 'Model').
	 *
	 * @param assoc the association, may be null
	 * @param assocPath the path declared on the association, may be empty
	 * @return true for a labeling group column without path
	 */
	private boolean isEntityLabelingGroup(QName assoc, String assocPath) {
		return PLMModel.ASSOC_ILL_GRP.equals(assoc) && StringUtils.isEmpty(assocPath);
	}

	/**
	 * Looks a labeling group up in the labeling list of the template of the imported entity, where the
	 * groups of the 'Model' mode are stored. Nothing is looked up when the template has no such list,
	 * so that a group of another entity is never linked.
	 *
	 * @param importContext the import context
	 * @param lookup what identifies the group
	 * @return the group of the template, or null when the entity has no template or the template no such group
	 * @throws ImporterException if several groups match an explicit key
	 */
	private NodeRef findTargetNodeInTemplateLabelingList(ImportContext importContext, TargetLookup lookup) throws ImporterException {
		NodeRef entityNodeRef = importContext.getEntityNodeRef();
		NodeRef entityTplNodeRef = entityNodeRef == null ? null
				: associationService.getTargetAssoc(entityNodeRef, BeCPGModel.ASSOC_ENTITY_TPL_REF);
		NodeRef templateLabelingList = entityTplNodeRef == null ? null : findLabelingList(entityTplNodeRef);
		if (logger.isDebugEnabled()) {
			logger.debug("Labeling group not found on the entity, labeling list of its template: " + templateLabelingList);
		}
		return templateLabelingList == null ? null : findTargetNodeInParent(importContext, lookup, templateLabelingList);
	}

	private NodeRef findLabelingList(NodeRef entityNodeRef) {
		if (entityNodeRef == null) {
			return null;
		}
		NodeRef listContainer = entityListDAO.getListContainer(entityNodeRef);
		return listContainer == null ? null : entityListDAO.getList(listContainer, PLMModel.TYPE_INGLABELINGLIST);
	}

	/**
	 * What identifies the target of an association column.
	 */
	private static final class TargetLookup {
		private final PropertyDefinition propDef;
		private final QName type;
		private final String value;
		private final ClassMapping classMapping;
		private final QName assocKey;

		private TargetLookup(PropertyDefinition propDef, QName type, String value, ClassMapping classMapping, QName assocKey) {
			this.propDef = propDef;
			this.type = type;
			this.value = value;
			this.classMapping = classMapping;
			this.assocKey = assocKey;
		}
	}

	/**
	 * Builds the key properties a target is looked up by when the column declares no key: the first
	 * key of the mapping of the target type, else its code, else its name.
	 *
	 * @param classMapping the mapping of the target type, may be null
	 * @param type the target type
	 * @param value the value of the column
	 * @return the key properties of the lookup
	 */
	private Map<QName, Serializable> buildTargetKeyProperties(ClassMapping classMapping, QName type, String value) {
		Map<QName, Serializable> properties = new HashMap<>();
		if ((classMapping != null) && (classMapping.getNodeColumnKeys() != null) && !classMapping.getNodeColumnKeys().isEmpty()) {
			properties.put(classMapping.getNodeColumnKeys().get(0), value);
		} else if (hasCodeAspect(type)) {
			properties.put(BeCPGModel.PROP_CODE, value);
		} else {
			properties.put(RemoteHelper.getPropName(type, entityDictionaryService), value);
		}
		return properties;
	}

	private boolean hasCodeAspect(QName type) {
		TypeDefinition typeDef = entityDictionaryService.getType(type);
		if ((typeDef != null) && (typeDef.getDefaultAspects() != null)) {
			for (AspectDefinition aspectDef : typeDef.getDefaultAspects()) {
				if (aspectDef.getName().equals(BeCPGModel.ASPECT_CODE)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * Finds the target of an association by the key the column declares with
	 * <code>@Assoc(key="...")</code>, whether or not the target type has a mapping. A key matching
	 * several nodes is rejected instead of silently linking the first one: versions and templates are
	 * ignored, and working copies, branches and deleted nodes are only used when nothing else matches.
	 *
	 * @param type the target type
	 * @param key the property identifying the target
	 * @param value the value of the column
	 * @param parentRef the folder to look in, or null to look in the whole repository
	 * @return the target, or null when no node matches
	 * @throws ImporterException if several nodes match the key
	 */
	private NodeRef findTargetNodeByExplicitKey(QName type, QName key, String value, NodeRef parentRef) throws ImporterException {
		if (NodeRef.isNodeRef(value)) {
			return new NodeRef(value);
		}

		BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery().ofType(type).andPropEquals(key, value);
		if (parentRef != null) {
			queryBuilder.inParent(parentRef);
		}

		List<NodeRef> candidates = new ArrayList<>();
		List<NodeRef> activeCandidates = new ArrayList<>();
		for (NodeRef candidate : queryBuilder.inDB().ftsLanguage().list()) {
			if (!nodeService.hasAspect(candidate, BeCPGModel.ASPECT_COMPOSITE_VERSION) && !nodeService.hasAspect(candidate, BeCPGModel.ASPECT_ENTITY_TPL)) {
				candidates.add(candidate);
				if (isActiveNode(candidate)) {
					activeCandidates.add(candidate);
				}
			}
		}

		if (activeCandidates.size() > 1) {
			throw new ImporterException(I18NUtil.getMessage(ImportHelper.MSG_ERROR_TARGET_ASSOC_SEVERAL, getTypeTitle(type), value));
		}
		if (!activeCandidates.isEmpty()) {
			return activeCandidates.get(0);
		}
		return candidates.isEmpty() ? null : candidates.get(0);
	}

	/**
	 * @param nodeRef a node matching the key of a target
	 * @return true when the node is neither a working copy, a branch nor a deleted node
	 */
	private boolean isActiveNode(NodeRef nodeRef) {
		return !nodeService.hasAspect(nodeRef, ContentModel.ASPECT_WORKING_COPY) && !nodeService.hasAspect(nodeRef, BeCPGModel.ASPECT_ENTITY_BRANCH)
				&& !Boolean.TRUE.equals(nodeService.getProperty(nodeRef, BeCPGModel.PROP_IS_DELETED));
	}

	/**
	 * @param type a type
	 * @return the title of the type, or its name when it has none
	 */
	private String getTypeTitle(QName type) {
		TypeDefinition typeDef = entityDictionaryService.getType(type);
		if ((typeDef != null) && (typeDef.getTitle(entityDictionaryService) != null) && !typeDef.getTitle(entityDictionaryService).isEmpty()) {
			return typeDef.getTitle(entityDictionaryService);
		}
		return type.toString();
	}

}
