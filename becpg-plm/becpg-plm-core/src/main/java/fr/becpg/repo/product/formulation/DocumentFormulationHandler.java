package fr.becpg.repo.product.formulation;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.service.cmr.model.FileFolderService;
import org.alfresco.service.cmr.model.FileInfo;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.SystemState;
import fr.becpg.repo.entity.EntityService;
import fr.becpg.repo.expressions.ExpressionService;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.formulation.spel.SpelFormulaService;
import fr.becpg.repo.formulation.spel.SpelHelper;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.helper.PropertiesHelper;
import fr.becpg.repo.helper.RepoService;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.hierarchy.HierarchicalEntity;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.SupplierData;
import fr.becpg.repo.product.data.ScorableEntity;
import fr.becpg.repo.product.data.document.DocumentTypeItem;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.L2CacheSupport;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.repository.model.StateableEntity;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.survey.data.SurveyListDataItem;
import fr.becpg.repo.survey.data.SurveyableEntity;
import fr.becpg.repo.survey.helper.SurveyableEntityHelper;

/**
 * <p>
 * DocumentFormulationHandler class.
 * </p>
 *
 * <p>
 * Handles the document creation and management based on DocumentTypeItem configurations.
 * Documents can be automatically generated based on product characteristics, including label claims.
 * </p>
 *
 * <p>
 * Key features:
 * <ul>
 *   <li>Automatic document creation based on product characteristics</li>
 *   <li>Calculation of mandatory status from properties, linked characteristics, or formulas</li>
 *   <li>Special handling of label claims - claims must be marked as claimed (isClaimed=true) to make documents mandatory</li>
 *   <li>Synchronization of document states with product states</li>
 *   <li>Support for dynamic document naming through templates</li>
 * </ul>
 * </p>
 *
 * @author matthieu
 */
public class DocumentFormulationHandler extends FormulationBaseHandler<RepositoryEntity> {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(DocumentFormulationHandler.class);

	/** Constant <code>MESSAGE_DOCUMENT_FORMULATION_ERROR="message.formulate.document.error"</code> */
	public static final String MESSAGE_DOCUMENT_FORMULATION_ERROR = "message.formulate.document.error";

	/** Constant <code>MESSAGE_DOCUMENT_MANDATORY="message.formulate.document.mandatory"</code> */
	private static final String MESSAGE_DOCUMENT_MANDATORY = "message.formulate.document.mandatory";

	private FileFolderService fileFolderService;
	private NodeService nodeService;
	private NodeService mlNodeService;
	private NamespaceService namespaceService;
	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;
	private AssociationService associationService;
	private EntityService entityService;
	private RepoService repoService;
	private ExpressionService expressionService;
	private SpelFormulaService formulaService;
	private BehaviourFilter policyBehaviourFilter;

	/**
	 * <p>
	 * Setter for the field <code>fileFolderService</code>.
	 * </p>
	 *
	 * @param fileFolderService a {@link org.alfresco.service.cmr.model.FileFolderService} object.
	 */
	public void setFileFolderService(FileFolderService fileFolderService) {
		this.fileFolderService = fileFolderService;
	}

	/**
	 * <p>
	 * Setter for the field <code>nodeService</code>.
	 * </p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object.
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>
	 * Setter for the field <code>namespaceService</code>.
	 * </p>
	 *
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object.
	 */
	public void setNamespaceService(NamespaceService namespaceService) {
		this.namespaceService = namespaceService;
	}

	/**
	 * <p>
	 * Setter for the field <code>alfrescoRepository</code>.
	 * </p>
	 *
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object for accessing repository entities.
	 */
	public void setAlfrescoRepository(AlfrescoRepository<RepositoryEntity> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/**
	 * <p>
	 * Setter for the field <code>associationService</code>.
	 * </p>
	 *
	 * @param associationService a {@link fr.becpg.repo.helper.AssociationService} object.
	 */
	public void setAssociationService(AssociationService associationService) {
		this.associationService = associationService;
	}

	/**
	 * <p>
	 * Setter for the field <code>mlNodeService</code>.
	 * </p>
	 *
	 * @param mlNodeService a {@link org.alfresco.service.cmr.repository.NodeService} object for multilingual node operations.
	 */
	public void setMlNodeService(NodeService mlNodeService) {
		this.mlNodeService = mlNodeService;
	}

	/**
	 * <p>
	 * Setter for the field <code>entityService</code>.
	 * </p>
	 *
	 * @param entityService a {@link fr.becpg.repo.entity.EntityService} object for entity operations.
	 */
	public void setEntityService(EntityService entityService) {
		this.entityService = entityService;
	}

	/**
	 * <p>
	 * Setter for the field <code>repoService</code>.
	 * </p>
	 *
	 * @param repoService a {@link fr.becpg.repo.helper.RepoService} object for repository operations.
	 */
	public void setRepoService(RepoService repoService) {
		this.repoService = repoService;
	}

	/**
	 * <p>
	 * Setter for the field <code>expressionService</code>.
	 * </p>
	 *
	 * @param expressionService a {@link fr.becpg.repo.expressions.ExpressionService} object for expression evaluation.
	 */
	public void setExpressionService(ExpressionService expressionService) {
		this.expressionService = expressionService;
	}

	/**
	 * <p>
	 * Setter for the field <code>formulaService</code>.
	 * </p>
	 *
	 * @param formulaService a {@link fr.becpg.repo.formulation.spel.SpelFormulaService} object for SpEL formula evaluation.
	 */
	public void setFormulaService(SpelFormulaService formulaService) {
		this.formulaService = formulaService;
	}

	/**
	 * <p>Setter for the field <code>policyBehaviourFilter</code>.</p>
	 *
	 * @param policyBehaviourFilter a {@link org.alfresco.repo.policy.BehaviourFilter} object
	 */
	public void setPolicyBehaviourFilter(BehaviourFilter policyBehaviourFilter) {
		this.policyBehaviourFilter = policyBehaviourFilter;
	}

	/**
	 * {@inheritDoc}
	 * <p>
	 * Process method that manages documents for a product based on document types.
	 * This method performs the following tasks:
	 * <ol>
	 *   <li>Identifies existing documents for the product</li>
	 *   <li>Creates new documents for matching document types that don't have documents yet</li>
	 *   <li>Updates the mandatory status of all documents based on document type settings</li>
	 *   <li>Updates document states to synchronize with the product state</li>
	 * </ol>
	 * </p>
	 * <p>
	 * For label claims, this process ensures that documents are only marked as mandatory
	 * when the associated claims are actually claimed (isClaimed=true). This is crucial for
	 * handling cases where products have multiple label claims with different claim statuses.
	 * </p>
	 */
	@Override
	public boolean process(RepositoryEntity repositoryEntity) {

		if (repositoryEntity.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL) || (repositoryEntity instanceof ProductSpecificationData)
				|| (repositoryEntity.getNodeRef() == null) || L2CacheSupport.isCacheOnlyEnable()) {
			return true;
		}

		logger.debug("DocumentFormulationHandler::process() <- " + repositoryEntity.getNodeRef());

		// Map to track documents by their document type
		Map<NodeRef, List<NodeRef>> docByType = entityService.getDocumentsByType(repositoryEntity.getNodeRef());

		// Process all document types to generate documents if needed
		for (NodeRef docTypeNodeRef : BeCPGQueryBuilder.createQuery().ofType(BeCPGModel.TYPE_DOCUMENT_TYPE).inDB().list()) {
			DocumentTypeItem docTypeItem = (DocumentTypeItem) alfrescoRepository.findOne(docTypeNodeRef);

			if ((docTypeItem.isSynchronisedDocumentType() && !isDocTypeDeleted(docTypeItem) && isDocTypeMatchProduct(repositoryEntity, docTypeItem))
					&& !docByType.containsKey(docTypeNodeRef)) {
				// Create new document if it doesn't exist yet
				NodeRef docNodeRef = createDocument(repositoryEntity, docTypeItem);
				if (docNodeRef != null) {
					List<NodeRef> docList = new ArrayList<>();
					docList.add(docNodeRef);
					docByType.put(docTypeNodeRef, docList);
				}
			}
		}

		StandardEvaluationContext context = formulaService.createEntitySpelContext(repositoryEntity);

		// Process all documents to update their state and mandatory status
		for (Map.Entry<NodeRef, List<NodeRef>> entry : docByType.entrySet()) {
			NodeRef docTypeNodeRef = entry.getKey();
			List<NodeRef> docNodeRefs = entry.getValue();

			DocumentTypeItem docTypeItem = (DocumentTypeItem) alfrescoRepository.findOne(docTypeNodeRef);

			boolean isMandatory = false;
			for (NodeRef docNodeRef : docNodeRefs) {
				String documentState = (String) nodeService.getProperty(docNodeRef, BeCPGModel.PROP_DOCUMENT_STATE);

				//We do not delete but set mandatory to false
				//A document type flagged as deleted is treated exactly like one that no longer matches the
				//product: the placeholder it generated is withdrawn when nothing was ever uploaded on it
				//(state still Simulation), and merely made non mandatory once it carries a file.
				if (isDocTypeDeleted(docTypeItem)
						|| (docTypeItem.isSynchronisedDocumentType() && !isDocTypeMatchProduct(repositoryEntity, docTypeItem))) {

					if (SystemState.Simulation.toString().equals(documentState)) {
						nodeService.deleteNode(docNodeRef);
						break;
					}

				} else {
					// Update document mandatory status
					isMandatory = calculateDocumentIsMandatory(repositoryEntity, docTypeItem, context);
				}

				nodeService.setProperty(docNodeRef, BeCPGModel.PROP_DOCUMENT_IS_MANDATORY, isMandatory);

				
				if(repositoryEntity instanceof ScorableEntity scorableEntity) {
					if (isMandatory && SystemState.Simulation.toString().equals(documentState)) {
						scorableEntity.getReqCtrlList()
								.add(RequirementListDataItem.forbidden()
										.withMessage(MLTextHelper.getI18NMessage(MESSAGE_DOCUMENT_MANDATORY,
												mlNodeService.getProperty(docTypeItem.getNodeRef(), BeCPGModel.PROP_CHARACT_NAME)))
										.withCharact(docTypeItem.getNodeRef()).ofDataType(RequirementDataType.Completion));
					}
				}

				// Update document category
				nodeService.setProperty(docNodeRef, BeCPGModel.PROP_DOCUMENT_CATEGORY, docTypeItem.getCategory());

				// Add entity reference
				associationService.update(docNodeRef, BeCPGModel.ASSOC_DOCUMENT_ENTITY_REF, repositoryEntity.getNodeRef());

				// Update document state and effectivity dates
				if(repositoryEntity instanceof StateableEntity stateableEntity) {
					updateDocumentState(stateableEntity, docNodeRef);
				}
			}
		}

		return true;
	}

	/**
	 * Has the document type been flagged as deleted?
	 * <p>
	 * A document type is a characteristic, and a characteristic is retired by ticking
	 * {@code bcpg:isDeleted} rather than by removing the node — the documents already filed
	 * against it must keep naming what they are. A retired type must therefore stop generating
	 * its placeholder without being unlinked from the hierarchies it names.
	 *
	 * @param docTypeItem the document type configuration
	 * @return true when the type is retired
	 */
	private boolean isDocTypeDeleted(DocumentTypeItem docTypeItem) {
		return (docTypeItem.getNodeRef() != null)
				&& Boolean.TRUE.equals(nodeService.getProperty(docTypeItem.getNodeRef(), BeCPGModel.PROP_IS_DELETED));
	}

	/**
	 * Creates a new document for the given document type and product data.
	 * <p>
	 * This method creates a document in the destination folder specified by the document type,
	 * or uses the default supplier documents path if none is specified. It generates the document name,
	 * adds the necessary aspects and associations, and initializes the document state.
	 * </p>
	 *
	 * @param productData the product data for which to create the document
	 * @param docTypeItem the document type configuration
	 * @return the NodeRef of the created document, or null if creation failed
	 */
	private NodeRef createDocument(RepositoryEntity productData, DocumentTypeItem docTypeItem) {

		NodeRef destFolder = getOrCreateDestinationFolder(productData.getNodeRef(), DocumentDestinationPath.of(docTypeItem.getDestPath()));

		// Generate document name using the template format
		String documentName = PropertiesHelper.cleanName(generateDocumentName(productData, docTypeItem));

		NodeRef docNodeRef = nodeService.getChildByName(destFolder, ContentModel.ASSOC_CONTAINS, documentName);

		if (docNodeRef == null) {
			// Create the document file
			FileInfo fileInfo = fileFolderService.create(destFolder, documentName, ContentModel.TYPE_CONTENT);
			docNodeRef = fileInfo.getNodeRef();
		}

		try {
			policyBehaviourFilter.disableBehaviour(ContentModel.ASPECT_AUDITABLE);
			// Add document aspect
			Map<QName, Serializable> aspectProps = new HashMap<>();
			nodeService.addAspect(docNodeRef, BeCPGModel.ASPECT_DOCUMENT_ASPECT, aspectProps);

			// Add document type reference
			associationService.update(docNodeRef, BeCPGModel.ASSOC_DOCUMENT_TYPE_REF, docTypeItem.getNodeRef());

			// Initialize state to Simulation
			nodeService.setProperty(docNodeRef, BeCPGModel.PROP_DOCUMENT_STATE, SystemState.Simulation);
		} finally {
			policyBehaviourFilter.enableBehaviour(ContentModel.ASPECT_AUDITABLE);
		}

		return docNodeRef;

	}

	/**
	 * Returns the destination folder of a document, creating the missing folders of its path (#38287).
	 *
	 * @param entityNodeRef the entity the document belongs to
	 * @param destinationPath the destination path of the document type
	 * @return the destination folder, the entity itself when the path has no segment
	 */
	private NodeRef getOrCreateDestinationFolder(NodeRef entityNodeRef, DocumentDestinationPath destinationPath) {
		NodeRef folderNodeRef = entityNodeRef;
		for (String segment : destinationPath.segments()) {
			NodeRef parentNodeRef = folderNodeRef;
			folderNodeRef = findSubFolder(parentNodeRef, segment).orElseGet(() -> createSubFolder(parentNodeRef, segment));
		}
		return folderNodeRef;
	}

	/**
	 * Looks for a sub-folder by path key (translated name), then by path QName or folder name.
	 *
	 * @param parentNodeRef the folder to look into
	 * @param segment a path key such as SupplierDocuments, or a folder name
	 * @return the sub-folder, empty when it does not exist
	 */
	private Optional<NodeRef> findSubFolder(NodeRef parentNodeRef, String segment) {
		String translatedName = TranslateHelper.getTranslatedPath(segment);
		if (translatedName != null) {
			NodeRef folderNodeRef = nodeService.getChildByName(parentNodeRef, ContentModel.ASSOC_CONTAINS, translatedName);
			if (folderNodeRef != null) {
				return Optional.of(folderNodeRef);
			}
		}
		return Optional.ofNullable(repoService.getFolderByPath(parentNodeRef, segment));
	}

	/**
	 * Creates a sub-folder named after the translation of the path key, or after the segment itself.
	 * The association name follows the entity templates convention, so the folder matches the one of a new entity.
	 *
	 * @param parentNodeRef the folder to create the sub-folder in
	 * @param segment a path key such as SupplierDocuments, or a folder name
	 * @return the created sub-folder
	 */
	private NodeRef createSubFolder(NodeRef parentNodeRef, String segment) {
		String translatedName = TranslateHelper.getTranslatedPath(segment);
		String folderName = PropertiesHelper.cleanFolderName(translatedName != null ? translatedName : segment);
		if (logger.isDebugEnabled()) {
			logger.debug("Create the document destination folder '" + folderName + "' in " + parentNodeRef);
		}
		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(ContentModel.PROP_NAME, folderName);
		return nodeService.createNode(parentNodeRef, ContentModel.ASSOC_CONTAINS,
				QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, QName.createValidLocalName(segment)), ContentModel.TYPE_FOLDER, properties)
				.getChildRef();
	}

	/**
	 * Generates a document name using the template format specified in the document type.
	 * <p>
	 * The template can include placeholders that are replaced with actual values.
	 * Example: {cm:name} - {doc_bcpg:charactName}
	 * </p>
	 * <p>
	 * If no format is specified or the generated name is empty, it falls back to using
	 * the characteristic name as the document name.
	 * </p>
	 *
	 * @param productData the product data used for variable substitution
	 * @param docTypeItem the document type containing the name format template
	 * @return the generated document name
	 */
	private String generateDocumentName(RepositoryEntity productData, DocumentTypeItem docTypeItem) {
		String nameFormat = docTypeItem.getNameFormat();
		String documentName = docTypeItem.getCharactName();

		if ((nameFormat != null) && !nameFormat.isBlank()) {
			String generatedName = expressionService.extractExpr(productData.getNodeRef(), docTypeItem.getNodeRef(), nameFormat);
			if ((generatedName != null) && !generatedName.isBlank()) {
				documentName = generatedName;
			}
		}

		if (FilenameUtils.getExtension(documentName).isEmpty()) {
			documentName += ".pdf";
		}

		return documentName;
	}

	/**
	 * Updates document state based on document type settings and current state.
	 * <p>
	 * This method synchronizes the document state with the product state:
	 * - If product is Valid, the document state is set to Valid
	 * - If product is Stopped, the document state is set to Stopped
	 * - If product is Archived, the document state is set to Archived
	 * </p>
	 *
	 * @param stateableEntity the product data containing the state to synchronize with
	 * @param docNodeRef the node reference of the document to update
	 */
	private void updateDocumentState(StateableEntity stateableEntity, NodeRef docNodeRef) {

		// Get current document state
		String documentState = (String) nodeService.getProperty(docNodeRef, BeCPGModel.PROP_DOCUMENT_STATE);

		if (SystemState.ToValidate.toString().equals(documentState)) {
			if (SystemState.Valid.toString().equals(stateableEntity.getEntityState())) {
				nodeService.setProperty(docNodeRef, BeCPGModel.PROP_DOCUMENT_STATE, SystemState.Valid.toString());
			} else if (SystemState.Stopped.toString().equals(stateableEntity.getEntityState())) {
				nodeService.setProperty(docNodeRef, BeCPGModel.PROP_DOCUMENT_STATE, SystemState.Stopped.toString());
			} else if (SystemState.Archived.toString().equals(stateableEntity.getEntityState())) {
				nodeService.setProperty(docNodeRef, BeCPGModel.PROP_DOCUMENT_STATE, SystemState.Archived.toString());
			}
		}

	}

	/**
	 * Calculates if a document is mandatory based on document type settings.
	 *
	 * For label claims, they must be claimed (isClaimed=true) to make a document mandatory.
	 * For other characteristics, they just need to be present in the product.
	 *
	 * @param repositoryEntity the product data containing characteristics
	 * @param docTypeItem the document type to check
	 * @param context the evaluation context for formula evaluation
	 * @return true if the document is mandatory, false otherwise
	 */
	private boolean calculateDocumentIsMandatory(RepositoryEntity repositoryEntity, DocumentTypeItem docTypeItem,
			StandardEvaluationContext context) {

		// Check if explicitly mandatory
		if (Boolean.TRUE.equals(docTypeItem.getIsMandatory())) {
			return true;
		}

		// Check if there's a formula to evaluate
		String formulaText = docTypeItem.getFormula();
		if ((formulaText != null) && !formulaText.trim().isEmpty()) {
			try {
				String[] formulas = SpelHelper.formatMTFormulas(formulaText);
				for (String formula : formulas) {

					Matcher varFormulaMatcher = SpelHelper.formulaVarPattern.matcher(formula);
					if (varFormulaMatcher.matches()) {
						Expression exp = formulaService.parseExpression(varFormulaMatcher.group(2));
						context.setVariable(varFormulaMatcher.group(1), exp.getValue(context));
					} else {
						Expression exp = formulaService.parseExpression(formula);
						Object ret = exp.getValue(context);
						if (ret instanceof Boolean mandatory) {
							return mandatory;
						} else {
							if(repositoryEntity instanceof ScorableEntity scorableEntity) {
								scorableEntity.getReqCtrlList()
									.add(RequirementListDataItem.tolerated()
											.withMessage(MLTextHelper.getI18NMessage(MESSAGE_DOCUMENT_FORMULATION_ERROR,
													mlNodeService.getProperty(docTypeItem.getNodeRef(), BeCPGModel.PROP_CHARACT_NAME),
													I18NUtil.getMessage("message.formulate.formula.incorrect.type.boolean", Locale.getDefault())))
											.withCharact(docTypeItem.getNodeRef()).ofDataType(RequirementDataType.Formulation));
							}
						}
					}
				}
			} catch (Exception e) {
				logger.error("Error evaluating document mandatory formula: " + formulaText, e);

				if(repositoryEntity instanceof ScorableEntity scorableEntity) {
					scorableEntity.getReqCtrlList()
						.add(RequirementListDataItem.tolerated()
								.withMessage(MLTextHelper.getI18NMessage(MESSAGE_DOCUMENT_FORMULATION_ERROR,
										mlNodeService.getProperty(docTypeItem.getNodeRef(), BeCPGModel.PROP_CHARACT_NAME), e.getLocalizedMessage()))
								.withCharact(docTypeItem.getNodeRef()).ofDataType(RequirementDataType.Formulation));
				}

			}
		}

		return false;
	}

	/**
	 * Checks if a document type matches the product based on multiple criteria.
	 * <p>
	 * The matching is based on the following criteria, all of which must be satisfied:
	 * <ul>
	 *   <li>Product type: The product type must match one of the linked types in the document type</li>
	 *   <li>Hierarchy: The product hierarchy must match one of the linked hierarchies in the document type</li>
	 *   <li>Characteristics: At least one of the linked characteristics must be present in the product</li>
	 *   <li>Subsidiary: If specified, at least one subsidiary must match between product and document type</li>
	 *   <li>Plants: If specified, at least one plant must match between product and document type</li>
	 * </ul>
	 * </p>
	 *
	 * @param repositoryEntity the product data to check for a match
	 * @param docTypeItem the document type configuration
	 * @return true if the document type matches the product, false otherwise
	 */
	private boolean isDocTypeMatchProduct(RepositoryEntity repositoryEntity, DocumentTypeItem docTypeItem) {
		// Check product type match
		List<String> linkedTypes = docTypeItem.getLinkedTypes();
		if (CollectionUtils.isNotEmpty(linkedTypes)) {
			QName productTypeQName = nodeService.getType(repositoryEntity.getNodeRef());
			boolean typeMatch = false;

			for (String typeName : linkedTypes) {
				QName typeQName = QName.createQName(typeName, namespaceService);
				if (productTypeQName.equals(typeQName)) {
					typeMatch = true;
					break;
				}
			}

			if (!typeMatch) {
				return false;
			}
		}

		if(repositoryEntity instanceof HierarchicalEntity hierarchicalEntity) {
			// Check hierarchy match
			List<NodeRef> linkedHierarchy = docTypeItem.getLinkedHierarchy();
			if (CollectionUtils.isNotEmpty(linkedHierarchy)) {
				NodeRef hierarchy1 = hierarchicalEntity.getHierarchy1();
				NodeRef hierarchy2 = hierarchicalEntity.getHierarchy2();
	
				boolean hierarchyMatch = false;
				for (NodeRef hierarchyRef : linkedHierarchy) {
					if (hierarchyRef.equals(hierarchy1) || hierarchyRef.equals(hierarchy2)) {
						hierarchyMatch = true;
						break;
					}
				}
	
				if (!hierarchyMatch) {
					return false;
				}
			}
		}

		// Check charact refs match
		List<NodeRef> linkedCharactRefs = docTypeItem.getLinkedCharactRefs();
		if (CollectionUtils.isNotEmpty(linkedCharactRefs)) {
			List<NodeRef> productCharacts = getProductCharacts(repositoryEntity);

			boolean charactMatch = false;
			for (NodeRef charactRef : linkedCharactRefs) {
				if (productCharacts.contains(charactRef)) {
					charactMatch = true;
					break;
				}
			}

			if (!charactMatch) {
				return false;
			}
		}

		// Check subsidiary match
		if(repositoryEntity instanceof ProductData productData) {
			List<NodeRef> subsidiaryRefs = docTypeItem.getSubsidiaryRefs();
			if (CollectionUtils.isNotEmpty(subsidiaryRefs)) {
				List<NodeRef> productSubsidiaries = productData.getSubsidiaryRefs();
	
				if (CollectionUtils.isEmpty(productSubsidiaries) || Collections.disjoint(subsidiaryRefs, productSubsidiaries)) {
					return false;
				}
			}
		}

		// Check plants match
		if(repositoryEntity instanceof ProductData productData) {
			List<NodeRef> plants = docTypeItem.getPlants();
			if (CollectionUtils.isNotEmpty(plants)) {
				List<NodeRef> productPlants = productData.getPlants();
	
				if (CollectionUtils.isEmpty(productPlants) || Collections.disjoint(plants, productPlants)) {
					return false;
				}
			}
		}
		

		return true;
	}

	/**
	 * Get all product characteristics for matching with document types.
	 * Note: This method returns ALL product characteristics, including ALL label claims
	 * (both claimed and unclaimed), certifications, and survey choices.
	 *
	 * @param repositoryEntity the product data containing characteristics
	 * @return list of node references for all product characteristics
	 */
	private List<NodeRef> getProductCharacts(RepositoryEntity repositoryEntity) {
		List<NodeRef> productCharacts = new ArrayList<>();

		// Get claims
		List<LabelClaimListDataItem> labelClaimList = null;
		if (repositoryEntity instanceof ProductData productData) {
			labelClaimList = productData.getLabelClaimList();
		} else if (repositoryEntity instanceof SupplierData supplierData) {
			labelClaimList = supplierData.getLabelClaimList();
		}

		if (CollectionUtils.isNotEmpty(labelClaimList)) {
			List<NodeRef> claims = labelClaimList.stream()
					.filter(p -> LabelClaimListDataItem.VALUE_CERTIFIED.equals(p.getLabelClaimValue()))
					.map(LabelClaimListDataItem::getLabelClaim).toList();
			if (CollectionUtils.isNotEmpty(claims)) {
				productCharacts.addAll(claims);
			}
		}

	
		if(repositoryEntity instanceof SurveyableEntity surveyableEntity) {
			// Get surveys with defensive null checks
			Map<String, List<SurveyListDataItem>> surveyMap = SurveyableEntityHelper.getNamesSurveyLists(alfrescoRepository, surveyableEntity);
			final List<SurveyListDataItem> surveyList = surveyMap == null ? List.of()
					: surveyMap.values().stream().filter(Objects::nonNull).flatMap(List::stream).filter(Objects::nonNull).toList();
	
			List<NodeRef> surveys = surveyList.isEmpty() ? List.of()
					: surveyList.stream().map(SurveyListDataItem::getChoices).filter(Objects::nonNull).flatMap(List::stream).filter(Objects::nonNull)
							.toList();
			if (CollectionUtils.isNotEmpty(surveys)) {
				productCharacts.addAll(surveys);
			}
		}

		return productCharacts;
	}
}
