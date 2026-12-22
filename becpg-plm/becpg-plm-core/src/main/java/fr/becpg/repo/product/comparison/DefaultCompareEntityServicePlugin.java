package fr.becpg.repo.product.comparison;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

import org.alfresco.model.ContentModel;
import org.alfresco.model.ForumModel;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.model.FileFolderService;
import org.alfresco.service.cmr.model.FileInfo;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.ContentData;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.service.namespace.RegexQNamePattern;
import org.alfresco.util.Pair;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.config.format.FormatMode;
import fr.becpg.config.format.PropertyFormats;
import fr.becpg.model.BeCPGModel;
import fr.becpg.model.DataListModel;
import fr.becpg.model.MPMModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.ReportModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.entity.comparison.AbstractComparableItem;
import fr.becpg.repo.entity.comparison.CharacteristicToCompare;
import fr.becpg.repo.entity.comparison.CompareEntityServicePlugin;
import fr.becpg.repo.entity.comparison.CompareResultDataItem;
import fr.becpg.repo.entity.comparison.CompositeComparableItem;
import fr.becpg.repo.entity.comparison.StructCompareOperator;
import fr.becpg.repo.entity.comparison.StructCompareResultDataItem;
import fr.becpg.repo.entity.datalist.MultiLevelDataListService;
import fr.becpg.repo.entity.datalist.data.DataListFilter;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.product.data.CurrentLevelQuantities;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.data.productList.ProcessListDataItem;
import fr.becpg.repo.product.formulation.PackagingHelper;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.model.BeCPGDataObject;
import fr.becpg.repo.repository.model.CompositionDataItem;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * <p>DefaultCompareEntityServicePlugin class.</p>
 *
 * @author matthieu, kevin
 * @version $Id: $Id
 */
@Service
public class DefaultCompareEntityServicePlugin implements CompareEntityServicePlugin {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(DefaultCompareEntityServicePlugin.class);

	/** Constant <code>COMPARISON_SEPARATOR=" - "</code> */
	private static final String COMPARISON_SEPARATOR = " - ";

	protected final AlfrescoRepository<BeCPGDataObject> alfrescoRepository;
	protected final PackagingHelper packagingHelper;
	protected final NodeService nodeService;
	private final DictionaryService dictionaryService;
	private final NamespaceService namespaceService;
	protected final AssociationService associationService;
	protected final AttributeExtractorService attributeExtractorService;
	private final EntityDictionaryService entityDictionaryService;
	private final EntityListDAO entityListDAO;
	private final MultiLevelDataListService multiLevelDataListService;
	private final FileFolderService fileFolderService;
	protected final SystemConfigurationService systemConfigurationService;

	@Autowired
	/**
	 * <p>Constructor for DefaultCompareEntityServicePlugin.</p>
	 *
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object
	 * @param packagingHelper a {@link fr.becpg.repo.product.formulation.PackagingHelper} object
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 * @param dictionaryService a {@link org.alfresco.service.cmr.dictionary.DictionaryService} object
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object
	 * @param associationService a {@link fr.becpg.repo.helper.AssociationService} object
	 * @param attributeExtractorService a {@link fr.becpg.repo.helper.AttributeExtractorService} object
	 * @param entityDictionaryService a {@link fr.becpg.repo.entity.EntityDictionaryService} object
	 * @param entityListDAO a {@link fr.becpg.repo.entity.EntityListDAO} object
	 * @param multiLevelDataListService a {@link fr.becpg.repo.entity.datalist.MultiLevelDataListService} object
	 * @param fileFolderService a {@link org.alfresco.service.cmr.model.FileFolderService} object
	 * @param systemConfigurationService a {@link fr.becpg.repo.system.SystemConfigurationService} object
	 */
	public DefaultCompareEntityServicePlugin(@Qualifier("alfrescoRepository") AlfrescoRepository<BeCPGDataObject> alfrescoRepository,
			@Qualifier("packagingHelper") PackagingHelper packagingHelper,
			@Qualifier("nodeService") NodeService nodeService,
			@Qualifier("dictionaryService") DictionaryService dictionaryService,
			@Qualifier("namespaceService") NamespaceService namespaceService,
			@Qualifier("associationService") AssociationService associationService,
			@Qualifier("attributeExtractorService") AttributeExtractorService attributeExtractorService,
			@Qualifier("entityDictionaryService") EntityDictionaryService entityDictionaryService,
			@Qualifier("entityListDAO") EntityListDAO entityListDAO,
			@Qualifier("multiLevelDataListService") MultiLevelDataListService multiLevelDataListService,
			@Qualifier("fileFolderService") FileFolderService fileFolderService,
			@Qualifier("systemConfigurationService") SystemConfigurationService systemConfigurationService) {
		this.alfrescoRepository = alfrescoRepository;
		this.packagingHelper = packagingHelper;
		this.nodeService = nodeService;
		this.dictionaryService = dictionaryService;
		this.namespaceService = namespaceService;
		this.associationService = associationService;
		this.attributeExtractorService = attributeExtractorService;
		this.entityDictionaryService = entityDictionaryService;
		this.entityListDAO = entityListDAO;
		this.multiLevelDataListService = multiLevelDataListService;
		this.fileFolderService = fileFolderService;
		this.systemConfigurationService = systemConfigurationService;
	}

	/**
	 * <p>customNames.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String customNames() {
		return systemConfigurationService.confValue("beCPG.comparison.name.format");
	}
	
	/**
	 * <p>customPivots.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String customPivots() {
		return systemConfigurationService.confValue("beCPG.comparison.pivots");
	}

	@Override
	/** {@inheritDoc} */
	public boolean isDefault() {
		return true;
	}

	@Override
	/** {@inheritDoc} */
	public void compareEntities(NodeRef entity1NodeRef, NodeRef entity2NodeRef, int nbEntities, int comparisonPosition,
			Map<String, CompareResultDataItem> comparisonMap, Map<String, List<StructCompareResultDataItem>> structCompareResults) {

		logger.debug("compare entity1NodeRef " + entity1NodeRef + " with " + entity2NodeRef);

		// compare entity properties
		compareNode(null, null, null, entity1NodeRef, entity2NodeRef, nbEntities, comparisonPosition, false, comparisonMap);
		// compare files properties
		String comparison = nodeService.getProperty(entity1NodeRef, ContentModel.PROP_NAME) + COMPARISON_SEPARATOR
				+ nodeService.getProperty(entity2NodeRef, ContentModel.PROP_NAME) + COMPARISON_SEPARATOR + "Documents";

		compareFiles(1, entity1NodeRef, entity2NodeRef, structCompareResults, new ArrayList<>(), comparison, true);

		// load datalists
		List<String> comparedDataLists = new ArrayList<>();
		List<NodeRef> dataLists1 = new ArrayList<>();
		NodeRef listsContainer1NodeRef = entityListDAO.getListContainer(entity1NodeRef);
		if (listsContainer1NodeRef != null) {
			dataLists1 = entityListDAO.getExistingListsNodeRef(listsContainer1NodeRef);
		}

		List<NodeRef> dataLists2 = new ArrayList<>();
		NodeRef listsContainer2NodeRef = entityListDAO.getListContainer(entity2NodeRef);
		if (listsContainer2NodeRef != null) {
			dataLists2 = entityListDAO.getExistingListsNodeRef(listsContainer2NodeRef);
		}
		for (NodeRef dataList1 : dataLists1) {
			QName dataListType = getDataListQName(dataList1);

			if (!BeCPGModel.TYPE_ENTITYLIST_ITEM.equals(dataListType)) {
				compareStructDatalist(entity1NodeRef, entity2NodeRef, dataListType, structCompareResults);

				// flat comparaison
				String dataListName1 = (String) nodeService.getProperty(dataList1, ContentModel.PROP_NAME);
				comparedDataLists.add(dataListName1);
				NodeRef dataList2NodeRef = null;
				if (dataLists2 != null) {
					for (NodeRef d : dataLists2) {
						String dataListName2 = (String) nodeService.getProperty(d, ContentModel.PROP_NAME);
						if (dataListName1.equals(dataListName2)) {
							dataList2NodeRef = d;
							break;
						}
					}
				}
				compareDataLists(dataListType, dataList1, dataList2NodeRef, nbEntities, comparisonPosition, comparisonMap);
			}
		}
		// compare dataLists2 that have not been compared
		logger.debug(" compare dataLists2 that have not been compared");
		if (dataLists2 != null) {
			for (NodeRef dataList2 : dataLists2) {

				String dataListName2 = (String) nodeService.getProperty(dataList2, ContentModel.PROP_NAME);

				if (!comparedDataLists.contains(dataListName2)) {

					QName dataListType = getDataListQName(dataList2);
					if (!BeCPGModel.TYPE_ENTITYLIST_ITEM.equals(dataListType)) {
						// structural comparison
						if (entityDictionaryService.isMultiLevelDataList(dataListType)) {
							compareStructDatalist(entity1NodeRef, entity2NodeRef, dataListType, structCompareResults);
						} else {
							comparedDataLists.add(dataListName2);
							compareDataLists(dataListType, null, dataList2, nbEntities, comparisonPosition, comparisonMap);
						}
					}
				}
			}
		}
	}

	/**
	 * <p>multiLevelComparison.</p>
	 *
	 * @param dataListType a {@link org.alfresco.service.namespace.QName} object
	 * @param charactName a {@link java.lang.String} object
	 * @param pivotKey a {@link java.lang.String} object
	 * @param entity1NodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param entity2NodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param nbEntities a int
	 * @param comparisonPosition a int
	 * @param comparisonMap a {@link java.util.Map} object
	 * @param totalQty an array of {@link double} objects
	 */
	protected void multiLevelComparison(QName dataListType, String charactName, String pivotKey, NodeRef entity1NodeRef, NodeRef entity2NodeRef,
			int nbEntities, int comparisonPosition, Map<String, CompareResultDataItem> comparisonMap, double[] totalQty) {
	}

	/**
	 * <p>compareFiles.</p>
	 *
	 * @param depthLevel a int
	 * @param entity1 a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param entity2 a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param structCompareResults a {@link java.util.Map} object
	 * @param structCompareListTMP a {@link java.util.List} object
	 * @param comparison a {@link java.lang.String} object
	 * @param rootInsert a boolean
	 * @return a {@link org.alfresco.util.Pair} object
	 */
	private Pair<List<StructCompareResultDataItem>, Boolean> compareFiles(int depthLevel, NodeRef entity1, NodeRef entity2,
			Map<String, List<StructCompareResultDataItem>> structCompareResults, List<StructCompareResultDataItem> structCompareListTMP,
			String comparison, boolean rootInsert) {

		logger.debug("Compare Files of level " + depthLevel + "   :: ON :entity1= " + entity1 + "  AND : entity2=" + entity2);
		List<FileInfo> filesInfo1 = entity1 == null ? new ArrayList<>() : fileFolderService.listFiles(entity1);
		List<FileInfo> filesInfo2 = entity2 == null ? new ArrayList<>() : fileFolderService.listFiles(entity2);
		Set<FileInfo> filesTreated1 = new HashSet<>();
		Set<FileInfo> filesTreated2 = new HashSet<>();

		List<StructCompareResultDataItem> structComparisonList = new ArrayList<>();

		Map<QName, String> properties1;
		Map<QName, String> properties2;

		for (FileInfo fileInfo1 : filesInfo1) {
			NodeRef fileNodeRef1 = fileInfo1.getNodeRef();
			String fileName1 = (String) nodeService.getProperty(fileNodeRef1, ContentModel.PROP_NAME);

			for (FileInfo fileInfo2 : filesInfo2) {
				NodeRef fileNodeRef2 = fileInfo2.getNodeRef();
				String fileName2 = (String) nodeService.getProperty(fileNodeRef2, ContentModel.PROP_NAME);

				if (fileName1.equals(fileName2)) {
					ContentData contentRef1 = (ContentData) nodeService.getProperty(fileNodeRef1, ContentModel.PROP_CONTENT);
					Long size1 = contentRef1 != null ? contentRef1.getSize() : null;

					ContentData contentRef2 = (ContentData) nodeService.getProperty(fileNodeRef2, ContentModel.PROP_CONTENT);
					Long size2 = contentRef2 != null ? contentRef2.getSize() : null;

					if ((size1 != null) && !size1.equals(size2)) {
						properties1 = new TreeMap<>();
						properties2 = new TreeMap<>();

						StructCompareResultDataItem structComparison = new StructCompareResultDataItem(ContentModel.TYPE_CONTENT, depthLevel,
								StructCompareOperator.Modified, null, fileNodeRef1, fileNodeRef2, properties1, properties2);
						structComparisonList.add(structComparison);

						logger.debug(" depthLevel= " + depthLevel + " , Operator= " + StructCompareOperator.Modified + ", null, fileNodeRef1 of "
								+ fileName1 + "= " + fileNodeRef1 + "" + ", fileNodeRef2 of " + fileName2 + "= " + fileNodeRef2 + " ::  size1 = "
								+ size1 + " :: size2 =  " + size2 + " , properties1=" + properties1.get(ContentModel.PROP_NAME) + " , properties2="
								+ properties2.get(ContentModel.PROP_NAME));

					} else {
						properties1 = new TreeMap<>();
						properties2 = new TreeMap<>();
						StructCompareResultDataItem structComparison = new StructCompareResultDataItem(ContentModel.TYPE_CONTENT, depthLevel,
								StructCompareOperator.Equal, null, fileNodeRef1, fileNodeRef2, properties1, properties2);
						structComparisonList.add(structComparison);

						logger.debug("StructCompareResultDataItam :::  dataFolderType= " + ContentModel.TYPE_CONTENT + " , depthLevel= " + depthLevel
								+ " , Operator= " + StructCompareOperator.Equal + ", null, fileNodeRef1 of " + fileName1 + "= " + fileNodeRef1
								+ ", fileNodeRef2 of " + fileName2 + "= " + fileNodeRef2 + " , properties1=" + properties1.get(ContentModel.PROP_NAME)
								+ " , properties2=" + properties2.get(ContentModel.PROP_NAME));

					}

					filesTreated1.add(fileInfo1);
					filesTreated2.add(fileInfo2);
					break;
				}
			}
		}

		for (FileInfo fileInfo1 : filesInfo1) {
			if (!filesTreated1.contains(fileInfo1)) {

				NodeRef fileNodeRef1 = fileInfo1.getNodeRef();
				String fileName1 = (String) nodeService.getProperty(fileNodeRef1, ContentModel.PROP_NAME);
				properties1 = new TreeMap<>();
				properties2 = new TreeMap<>();
				properties1.put(ContentModel.PROP_NAME, fileName1);

				StructCompareResultDataItem structComparison = new StructCompareResultDataItem(ContentModel.TYPE_CONTENT, depthLevel,
						StructCompareOperator.Removed, null, fileNodeRef1, null, properties1, properties2);
				structComparisonList.add(structComparison);

				logger.debug("StructCompareResultDataItam :::  dataFolderType= " + ContentModel.TYPE_CONTENT + " , depthLevel= " + depthLevel
						+ " , Operator= " + StructCompareOperator.Removed + ", null, fileNodeRef1 of " + fileName1 + "= " + fileNodeRef1
						+ ", fileNodeRef2 = null" + " , properties1=" + properties1.get(ContentModel.PROP_NAME) + " , properties2="
						+ properties2.get(ContentModel.PROP_NAME));

			}
		}

		for (FileInfo fileInfo2 : filesInfo2) {

			if (!filesTreated2.contains(fileInfo2)) {
				NodeRef fileNodeRef2 = fileInfo2.getNodeRef();
				String fileName2 = (String) nodeService.getProperty(fileNodeRef2, ContentModel.PROP_NAME);

				properties1 = new TreeMap<>();
				properties2 = new TreeMap<>();
				properties2.put(ContentModel.PROP_NAME, fileName2);
				logger.debug("StructCompareResultDataItam :::  dataFolderType= " + ContentModel.TYPE_CONTENT + " , depthLevel= " + depthLevel
						+ " , Operator= " + StructCompareOperator.Added + ", null, fileNodeRef1= null, fileNodeRef2 of " + fileName2 + "= "
						+ fileNodeRef2 + " , properties1=" + properties1.get(ContentModel.PROP_NAME) + " , properties2="
						+ properties2.get(ContentModel.PROP_NAME));
				StructCompareResultDataItem structComparison = new StructCompareResultDataItem(ContentModel.TYPE_CONTENT, depthLevel,
						StructCompareOperator.Added, null, null, fileNodeRef2, properties1, properties2);
				structComparisonList.add(structComparison);
			}

		}
		Pair<List<StructCompareResultDataItem>, Boolean> resultsArray = new Pair<>(structComparisonList,
				compareSubDocuments(depthLevel, entity1, entity2, structCompareListTMP, comparison));

		if (rootInsert) {
			createFolderStruc(entity1, entity2, structComparisonList, structCompareListTMP, depthLevel, false, false);
			structCompareResults.put(comparison, structCompareListTMP);

		}

		if ((isContainOperatorDifferentThan(StructCompareOperator.Equal, structComparisonList))) {
			resultsArray.setSecond(true);
		}
		return resultsArray;
	}

	/**
	 * <p>isContainOperatorDifferentThan.</p>
	 *
	 * @param equal a {@link fr.becpg.repo.entity.comparison.StructCompareOperator} object
	 * @param structComparisonList a {@link java.util.List} object
	 * @return a boolean
	 */
	private boolean isContainOperatorDifferentThan(StructCompareOperator equal, List<StructCompareResultDataItem> structComparisonList) {
		boolean isDifferentTo = false;

		for (StructCompareResultDataItem s : structComparisonList) {
			if (s.getOperator() != equal) {
				isDifferentTo = true;
				break;
			}
		}
		return isDifferentTo;
	}

	/**
	 * Compare sub-documents recursively.
	 *
	 * @param depthLevel current depth level in the tree
	 * @param entity1 first entity NodeRef (can be null)
	 * @param entity2 second entity NodeRef (can be null)
	 * @param structComparisonListTMP accumulator list to append results
	 * @param comparison comparison label/id
	 * @return false if at least one descendant file has an operator different than Equal, true otherwise.
	 */
	private boolean compareSubDocuments(int depthLevel, NodeRef entity1, NodeRef entity2, List<StructCompareResultDataItem> structComparisonListTMP,
			String comparison) {

		List<FileInfo> foldersInfo1 = entity1 == null ? new ArrayList<>(0) : fileFolderService.listFolders(entity1);
		List<FileInfo> foldersInfo2 = entity2 == null ? new ArrayList<>(0) : fileFolderService.listFolders(entity2);
		List<FileInfo> foldersTreaded2 = new ArrayList<>();
		boolean isOperatorFolderIsEqual = false;
		Pair<List<StructCompareResultDataItem>, Boolean> results = null;

		for (FileInfo folderInfo1 : foldersInfo1) {
			NodeRef folderNodeRef1 = folderInfo1.getNodeRef();
			String folderName1 = (String) nodeService.getProperty(folderNodeRef1, ContentModel.PROP_NAME);
			logger.debug("\n\nRetrieval  1 of folder Name  :" + folderName1);

			for (FileInfo folderInfo2 : foldersInfo2) {
				NodeRef folderNodeRef2 = folderInfo2.getNodeRef();
				String folderName2 = (String) nodeService.getProperty(folderNodeRef2, ContentModel.PROP_NAME);
				logger.debug("\n\nRetrieval  2 of folder Name   :" + folderName2);

				if (folderName1.equals(folderName2)) {

					results = compareFiles((depthLevel + 1), folderNodeRef1, folderNodeRef2, null, structComparisonListTMP, comparison, false);

					isOperatorFolderIsEqual = Boolean.TRUE.equals(results.getSecond()) ? true : isOperatorFolderIsEqual;
					createFolderStruc(folderNodeRef1, folderNodeRef2, results.getFirst(), structComparisonListTMP, depthLevel, true,
							results.getSecond());

					foldersTreaded2.add(folderInfo2);
					folderNodeRef1 = null;
					break;
				}
			}

			if ((folderNodeRef1 != null)) {
				// Suppression action
				results = compareFiles((depthLevel + 1), folderNodeRef1, null, null, structComparisonListTMP, comparison, false);
				isOperatorFolderIsEqual = Boolean.TRUE.equals(results.getSecond()) ? true : isOperatorFolderIsEqual;

				createFolderStruc(folderNodeRef1, null, results.getFirst(), structComparisonListTMP, depthLevel, true, results.getSecond());
			}

		}

		for (FileInfo folderInfo2 : foldersInfo2) {
			if (!foldersTreaded2.contains(folderInfo2)) {// Add Action
				NodeRef folderNodeRef2 = folderInfo2.getNodeRef();
				results = compareFiles((depthLevel + 1), null, folderNodeRef2, null, structComparisonListTMP, comparison, false);
				isOperatorFolderIsEqual = Boolean.TRUE.equals(results.getSecond()) ? true : isOperatorFolderIsEqual;

				createFolderStruc(null, folderNodeRef2, results.getFirst(), structComparisonListTMP, depthLevel, true, results.getSecond());
			}
		}

		return isOperatorFolderIsEqual;
	}

		/**
		 * Create a StructCompareResultDataItem which represent a folder. Then Merge
		 * 'structCompareList with the folder representation and structListFiles.
		 *
		 * @param folderNodeRef1 the folder node from the first tree (can be null)
		 * @param folderNodeRef2 the folder node from the second tree (can be null)
		 * @param structListFiles list of file comparisons within the folder
		 * @param structCompareList the list to merge into
		 * @param depthLevel current depth level
		 * @param root when true, create the folder parent entry
		 * @param setFolderOperator when true, set folder operator as Modified, otherwise Equal
		 */
		private void createFolderStruc(NodeRef folderNodeRef1, NodeRef folderNodeRef2, List<StructCompareResultDataItem> structListFiles,
			List<StructCompareResultDataItem> structCompareList, int depthLevel, boolean root, boolean setFolderOperator) {

		StructCompareOperator operator = setFolderOperator ? StructCompareOperator.Modified : StructCompareOperator.Equal;

		StructCompareResultDataItem structComparison = new StructCompareResultDataItem(ContentModel.TYPE_CONTENT, depthLevel, operator, null,
				folderNodeRef1, folderNodeRef2, new TreeMap<>(), new TreeMap<>());
		List<StructCompareResultDataItem> structListFilesInter = new ArrayList<>();

		if (root) {
			structListFilesInter.add(structComparison);
		}
		for (StructCompareResultDataItem s : structListFiles) {
			structListFilesInter.add(s);
		}

		for (StructCompareResultDataItem s : structCompareList) {
			structListFilesInter.add(s);
		}
		structCompareList.clear();
		for (StructCompareResultDataItem s : structListFilesInter) {
			structCompareList.add(s);
		}
	}

	/**
	 * <p>getDataListQName.</p>
	 *
	 * @param listNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link org.alfresco.service.namespace.QName} object
	 */
	private QName getDataListQName(NodeRef listNodeRef) {
		return QName.createQName((String) nodeService.getProperty(listNodeRef, DataListModel.PROP_DATALISTITEMTYPE), namespaceService);
	}

	/**
	 * <p>compareDataLists.</p>
	 *
	 * @param dataListType a {@link org.alfresco.service.namespace.QName} object
	 * @param dataList1NodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param dataList2NodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param nbEntities a int
	 * @param comparisonPosition a int
	 * @param comparisonMap a {@link java.util.Map} object
	 */
	private void compareDataLists(QName dataListType, NodeRef dataList1NodeRef, NodeRef dataList2NodeRef, int nbEntities, int comparisonPosition,
			Map<String, CompareResultDataItem> comparisonMap) {

		List<QName> pivotProperties = getPivotForComparison(dataListType);

		// look for characteristics that are in both entity
		List<CharacteristicToCompare> characteristicsToCmp = new ArrayList<>();

		if (!pivotProperties.isEmpty()) {

			// load characteristics
			List<NodeRef> dataListItems1 = new ArrayList<>();
			if (dataList1NodeRef != null) {
				dataListItems1 = entityListDAO.getListItems(dataList1NodeRef, dataListType);
			}

			List<NodeRef> dataListItems2 = new ArrayList<>();
			if (dataList2NodeRef != null) {
				dataListItems2 = entityListDAO.getListItems(dataList2NodeRef, dataListType);
			}

			Set<String> pivot1Keys = new HashSet<>();

			// composite datalist
			for (NodeRef dataListItem1 : dataListItems1) {
				NodeRef dataListItem2NodeRef = null;

				String pivot1Key = getKeyFromPivots(dataListItem1, pivotProperties);

				if (!pivot1Key.isEmpty()) {

					if (pivot1Keys.contains(pivot1Key)) {
						pivot1Key = pivot1Key + "|@";
					}
					pivot1Keys.add(pivot1Key);

					Set<String> pivot2Keys = new HashSet<>();

					for (NodeRef dataListItem2 : dataListItems2) {

						String pivot2Key = getKeyFromPivots(dataListItem2, pivotProperties);

						if (!pivot2Key.isEmpty()) {

							if (pivot2Keys.contains(pivot2Key)) {
								pivot2Key = pivot2Key + "|@";
							}
							pivot2Keys.add(pivot2Key);

							if (pivot1Key.equals(pivot2Key)) {
								dataListItem2NodeRef = dataListItem2;
								break;
							}
						}
					}

					if ((dataListItem2NodeRef == null) && logger.isDebugEnabled()) {
						logger.debug("Missing key: " + pivot1Key);
					}

					CharacteristicToCompare characteristicToCmp = new CharacteristicToCompare(pivot1Key, dataListItem1, dataListItem2NodeRef);
					characteristicsToCmp.add(characteristicToCmp);

				}
			}

			// compare charact that are not in DL1
			Set<String> pivot2Keys = new HashSet<>();
			for (NodeRef d : dataListItems2) {

				String pivot2Key = getKeyFromPivots(d, pivotProperties);

				if (!pivot2Key.isEmpty()) {

					if (pivot2Keys.contains(pivot2Key)) {
						pivot2Key = pivot2Key + "|@";
					}
					pivot2Keys.add(pivot2Key);

					if (!pivot1Keys.contains(pivot2Key)) {
						logger.debug("Missing key: " + pivot2Key);

						CharacteristicToCompare characteristicToCmp = new CharacteristicToCompare(pivot2Key, null, d);
						characteristicsToCmp.add(characteristicToCmp);
					}
				}
			}

			// Store total qty for before multiLevelComparison
			double[] totalQty = new double[nbEntities];

			// compare properties of characteristics
			for (CharacteristicToCompare c : characteristicsToCmp) {
				String dataListShortName = dataListType.getPrefixString();
				NodeRef itemNodeRef = (c.getNodeRef1() == null ? c.getNodeRef2() : c.getNodeRef1());
				String charactName = extractCharactName(itemNodeRef, entityDictionaryService.getDefaultPivotAssoc(dataListType));
				if ((customNames() != null) && customNames().contains(dataListShortName)) {
					String nameFormat = "";
					String[] dataTypesSplit = customNames().split(",");
					for (String dataType : dataTypesSplit) {
						if (dataType.contains(dataListShortName)) {
							/** example of custom names string:
							   bcpg:compoList|{bcpg:compoListProduct}-{bcpg:instruction},qa:controlList|{qa:clCharacts}-{qa:clDayNumber}-{qa:clUnit}
							**/
							nameFormat = dataType.split(Pattern.quote("|"))[1];
						}
					}
					if (!nameFormat.isEmpty() && (itemNodeRef != null)) {
						charactName = attributeExtractorService.extractExpr(nameFormat, itemNodeRef);
					}
				}

				// calculate total qty in g for each product
				if (c.getNodeRef1() != null) {
					calculateDataListsQty(c.getNodeRef1(), dataListType, comparisonMap, charactName, nbEntities, totalQty, 0);
				}

				if (c.getNodeRef2() != null) {
					calculateDataListsQty(c.getNodeRef2(), dataListType, comparisonMap, charactName, nbEntities, totalQty, comparisonPosition);
				}

				compareNode(dataListType, charactName, c.getPivotKey(), c.getNodeRef1(), c.getNodeRef2(), nbEntities, comparisonPosition, true,
						comparisonMap);
			}

			for (CharacteristicToCompare c : characteristicsToCmp) {
				String dataListShortName = dataListType.getPrefixString();
				NodeRef itemNodeRef = (c.getNodeRef1() == null ? c.getNodeRef2() : c.getNodeRef1());
				String charactName = extractCharactName(itemNodeRef, entityDictionaryService.getDefaultPivotAssoc(dataListType));
				if ((customNames() != null) && customNames().contains(dataListShortName)) {
					String nameFormat = "";
					String[] dataTypesSplit = customNames().split(",");
					for (String dataType : dataTypesSplit) {
						if (dataType.contains(dataListShortName)) {
							/**  example of custom names string:
							 bcpg:compoList|{bcpg:compoListProduct}-{bcpg:instruction},qa:controlList|{qa:clCharacts}-{qa:clDayNumber}-{qa:clUnit} **/
							nameFormat = dataType.split(Pattern.quote("|"))[1];
						}
					}
					if (!nameFormat.isEmpty() && (itemNodeRef != null)) {
						charactName = attributeExtractorService.extractExpr(nameFormat, itemNodeRef);
					}
				}

				multiLevelComparison(dataListType, charactName, c.getPivotKey(), c.getNodeRef1(), c.getNodeRef2(), nbEntities, comparisonPosition,
						comparisonMap, totalQty);
			}
		}
	}

	/**
	 * <p>calculateDataListsQty.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param dataListType a {@link org.alfresco.service.namespace.QName} object
	 * @param comparisonMap a {@link java.util.Map} object
	 * @param charactName a {@link java.lang.String} object
	 * @param nbEntities a int
	 * @param totalQty an array of {@link double} objects
	 * @param position a int
	 */
	private void calculateDataListsQty(NodeRef nodeRef, QName dataListType, Map<String, CompareResultDataItem> comparisonMap, String charactName,
			int nbEntities, double[] totalQty, int position) {
		CompositionDataItem item = null;
		CurrentLevelQuantities levelQuantities1 = null;
		ProductData productData = null;

		if (dataListType.equals(PLMModel.TYPE_COMPOLIST)) {
			var compoListItem = (CompoListDataItem) alfrescoRepository.findOne(nodeRef);
			if ((compoListItem != null) && (compoListItem.getComponent() != null)) {
				item = compoListItem;
				productData = (ProductData) alfrescoRepository.findOne(compoListItem.getComponent());
				levelQuantities1 = new CurrentLevelQuantities(alfrescoRepository, packagingHelper, productData, compoListItem);
				totalQty[position] += levelQuantities1.getQtyForProduct() * 1000;
			}
		} else if (dataListType.equals(PLMModel.TYPE_PACKAGINGLIST)) {
			var pakagingListItem = (PackagingListDataItem) alfrescoRepository.findOne(nodeRef);
			if ((pakagingListItem != null) && (pakagingListItem.getComponent() != null)) {
				item = pakagingListItem;
				productData = (ProductData) alfrescoRepository.findOne(pakagingListItem.getComponent());
				levelQuantities1 = new CurrentLevelQuantities(alfrescoRepository, productData, pakagingListItem);
				totalQty[position] += levelQuantities1.getQtyForProduct();
			}
		} else if (dataListType.equals(MPMModel.TYPE_PROCESSLIST)) {
			var processListItem = (ProcessListDataItem) alfrescoRepository.findOne(nodeRef);
			if ((processListItem != null) && (processListItem.getComponent() != null)) {
				item = processListItem;
				productData = (ProductData) alfrescoRepository.findOne(processListItem.getComponent());
				levelQuantities1 = new CurrentLevelQuantities(nodeService, alfrescoRepository, productData, processListItem);
				totalQty[position] += levelQuantities1.getQtyForProduct();
			}
		}

		if ((item != null) && (productData != null)) {
			calculateDataListQty(productData, item, comparisonMap, charactName, dataListType, charactName, nbEntities, position);
		}
	}

	/**
	 * <p>calculateDataListQty.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param item a {@link fr.becpg.repo.repository.model.CompositionDataItem} object
	 * @param comparisonMap a {@link java.util.Map} object
	 * @param charactName a {@link java.lang.String} object
	 * @param dataListType a {@link org.alfresco.service.namespace.QName} object
	 * @param pivotKey a {@link java.lang.String} object
	 * @param nbEntities a int
	 * @param comparisonPosition a int
	 */
	private void calculateDataListQty(ProductData productData, CompositionDataItem item, Map<String, CompareResultDataItem> comparisonMap,
			String charactName, QName dataListType, String pivotKey, int nbEntities, int comparisonPosition) {
		CurrentLevelQuantities levelQuantities = null;
		QName qtyProperty = null;
		Double qtyForProduct = null;

		if (PLMModel.TYPE_COMPOLIST.equals(dataListType)) {
			var compoListItem = (CompoListDataItem) item;
			levelQuantities = new CurrentLevelQuantities(alfrescoRepository, packagingHelper, productData, compoListItem);
			qtyProperty = PLMModel.PROP_COMPOLIST_QTY_FOR_PRODUCT;
			qtyForProduct = levelQuantities.getQtyForProduct() * 1000;
		} else if (PLMModel.TYPE_PACKAGINGLIST.equals(dataListType)) {
			var packagingListItem = (PackagingListDataItem) item;
			levelQuantities = new CurrentLevelQuantities(alfrescoRepository, productData, packagingListItem);
			qtyProperty = PLMModel.PROP_PACKAGINGLIST_QTY_FOR_PRODUCT;
			qtyForProduct = levelQuantities.getQtyForProduct();
		} else if (MPMModel.TYPE_PROCESSLIST.equals(dataListType)) {
			var processListItem = (ProcessListDataItem) item;
			levelQuantities = new CurrentLevelQuantities(nodeService, alfrescoRepository, productData, processListItem);
			qtyProperty = MPMModel.PROP_PL_QTY_FOR_PRODUCT;
			qtyForProduct = levelQuantities.getQtyForProduct();
		}

		if (qtyProperty != null) {
			String key = String.format("%s-%s-%s", dataListType, pivotKey, qtyProperty);
			CompareResultDataItem comparisonDataItem = comparisonMap.get(key);

			if (qtyForProduct != null) {
				if ((comparisonDataItem == null)) {
					String[] values = new String[nbEntities];
					values[comparisonPosition] = Double.toString(qtyForProduct);
					comparisonDataItem = new CompareResultDataItem(dataListType, charactName, pivotKey, qtyProperty, values);
					comparisonMap.put(key, comparisonDataItem);
				} else {
					String value = comparisonDataItem.getValues()[comparisonPosition];
					if (value != null) {
						qtyForProduct += Double.parseDouble(value);
					}
					String qtyForProductStr = Double.toString(qtyForProduct);
					comparisonDataItem.getValues()[comparisonPosition] = qtyForProductStr;

					if (!qtyForProductStr.equals(comparisonDataItem.getValues()[0])) {
						comparisonDataItem.setDifferent(true);
					}
				}
			}

			if (PLMModel.TYPE_COMPOLIST.equals(dataListType)) {
				for (CompoListDataItem compoItem : productData.getCompoList()) {
					ProductData itemProduct = (ProductData) alfrescoRepository.findOne(compoItem.getProduct());
					charactName = attributeExtractorService.extractPropName(compoItem.getProduct());
					calculateDataListQty(itemProduct, compoItem, comparisonMap, charactName, dataListType, charactName, nbEntities,
							comparisonPosition);
				}
			} else if (PLMModel.TYPE_PACKAGINGLIST.equals(dataListType)) {
				for (PackagingListDataItem packagingItem : productData.getPackagingList()) {
					ProductData itemProduct = (ProductData) alfrescoRepository.findOne(packagingItem.getProduct());
					charactName = attributeExtractorService.extractPropName(packagingItem.getProduct());
					calculateDataListQty(itemProduct, packagingItem, comparisonMap, charactName, dataListType, charactName, nbEntities,
							comparisonPosition);
				}
			} else if (MPMModel.TYPE_PROCESSLIST.equals(dataListType)) {
				for (ProcessListDataItem processItem : productData.getProcessList()) {
					ProductData itemProduct = (ProductData) alfrescoRepository.findOne(processItem.getProduct());
					charactName = attributeExtractorService.extractPropName(processItem.getProduct());
					calculateDataListQty(itemProduct, processItem, comparisonMap, charactName, dataListType, charactName, nbEntities,
							comparisonPosition);
				}
			}
		}
	}

	/**
	 * <p>extractCharactName.</p>
	 *
	 * @param itemNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param pivotAssoc a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link java.lang.String} object
	 */
	protected String extractCharactName(NodeRef itemNodeRef, QName pivotAssoc) {
		if (itemNodeRef != null) {
			if (pivotAssoc != null) {
				NodeRef part = associationService.getTargetAssoc(itemNodeRef, pivotAssoc);
				if ((part != null)) {
					return attributeExtractorService.extractPropName(part);
				} else {
					return "";
				}
			}

			return attributeExtractorService.extractPropName(itemNodeRef);
		}
		return null;
	}

	/** {@inheritDoc} */
	@Override
	public void compareStructDatalist(NodeRef entity1NodeRef, NodeRef entity2NodeRef, QName datalistType,
			Map<String, List<StructCompareResultDataItem>> structCompareResults) {

		QName pivotProperty = entityDictionaryService.getDefaultPivotAssoc(datalistType);

		if (pivotProperty != null) {
			MultiLevelListData listData1 = loadCompositeDataList(entity1NodeRef, datalistType);
			MultiLevelListData listData2 = loadCompositeDataList(entity2NodeRef, datalistType);

			if (logger.isDebugEnabled()) {
				logger.debug("listData1 " + listData1);
				logger.debug("listData2 " + listData2);
			}
			CompositeComparableItem compositeItem1 = new CompositeComparableItem(0, null, null);
			loadComparableItems(compositeItem1, listData1);

			CompositeComparableItem compositeItem2 = new CompositeComparableItem(0, null, null);
			loadComparableItems(compositeItem2, listData2);

			List<StructCompareResultDataItem> structComparisonList = new ArrayList<>();
			structCompareCompositeDataLists(datalistType, pivotProperty, structComparisonList, compositeItem1, compositeItem2);

			String comparison = nodeService.getProperty(entity1NodeRef, ContentModel.PROP_NAME) + COMPARISON_SEPARATOR
					+ nodeService.getProperty(entity2NodeRef, ContentModel.PROP_NAME) + COMPARISON_SEPARATOR
					+ dictionaryService.getType(datalistType).getTitle(dictionaryService);

			structCompareResults.put(comparison, structComparisonList);
		}
	}

	/**
	 * <p>loadCompositeDataList.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param datalistType a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object
	 */
	private MultiLevelListData loadCompositeDataList(NodeRef entityNodeRef, QName datalistType) {
		DataListFilter dataListFilter = new DataListFilter();
		dataListFilter.setDataType(datalistType);
		dataListFilter.setFilterId(DataListFilter.ALL_FILTER);
		dataListFilter.setEntityNodeRefs(Collections.singletonList(entityNodeRef));
		dataListFilter.updateMaxDepth(-1);
		return multiLevelDataListService.getMultiLevelListData(dataListFilter);
	}

	/**
	 * <p>loadComparableItems.</p>
	 *
	 * @param compositeItem a {@link fr.becpg.repo.entity.comparison.CompositeComparableItem} object
	 * @param listData a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object
	 */
	private void loadComparableItems(CompositeComparableItem compositeItem, MultiLevelListData listData) {

		for (Entry<NodeRef, MultiLevelListData> entry : listData.getTree().entrySet()) {
			if (entry.getValue().getEntityNodeRef() != null) {
				NodeRef nodeRef = entry.getKey();

				// TODO generic should be able to combine several properties
				// (ie:
				// EAN, Funtion,...)
				String pivot = (String) nodeService.getProperty(entry.getValue().getEntityNodeRef(), BeCPGModel.PROP_LEGAL_NAME);
				if (pivot == null) {
					pivot = entry.getValue().getEntityNodeRef().toString();
				}
				CompositeComparableItem c = new CompositeComparableItem(entry.getValue().getDepth(), pivot, nodeRef);
				addComparableItem(compositeItem, pivot, c);
				loadComparableItems(c, entry.getValue());
			}
		}
	}

	/**
	 * <p>addComparableItem.</p>
	 *
	 * @param compositeItem a {@link fr.becpg.repo.entity.comparison.CompositeComparableItem} object
	 * @param pivot a {@link java.lang.String} object
	 * @param c a {@link fr.becpg.repo.entity.comparison.AbstractComparableItem} object
	 */
	private void addComparableItem(CompositeComparableItem compositeItem, String pivot, AbstractComparableItem c) {
		String key = pivot;
		if (compositeItem.get(pivot) != null) {
			int keyCnt = 1;
			while (compositeItem.get(pivot + keyCnt) != null) {
				keyCnt++;
			}
			key += keyCnt;
		}
		compositeItem.add(key, c);
	}

	/**
	 * <p>structCompareCompositeDataLists.</p>
	 *
	 * @param entityListType a {@link org.alfresco.service.namespace.QName} object
	 * @param pivotProperty a {@link org.alfresco.service.namespace.QName} object
	 * @param strucComparisonList a {@link java.util.List} object
	 * @param compositeItem1 a {@link fr.becpg.repo.entity.comparison.CompositeComparableItem} object
	 * @param compositeItem2 a {@link fr.becpg.repo.entity.comparison.CompositeComparableItem} object
	 */
	private void structCompareCompositeDataLists(QName entityListType, QName pivotProperty, List<StructCompareResultDataItem> strucComparisonList,
			CompositeComparableItem compositeItem1, CompositeComparableItem compositeItem2) {

		if (compositeItem1 != null) {
			for (String key : compositeItem1.getItemList().keySet()) {

				AbstractComparableItem c1 = compositeItem1.get(key);
				AbstractComparableItem c2 = compositeItem2 == null ? null : compositeItem2.get(key);
				NodeRef nodeRef1 = c1.getNodeRef();
				NodeRef nodeRef2 = c2 == null ? null : c2.getNodeRef();

				StructCompareOperator operator = StructCompareOperator.Equal;

				Map<String, CompareResultDataItem> comparisonMap = new TreeMap<>();
				compareNode(entityListType, null, null, nodeRef1, nodeRef2, 2, 1, true, comparisonMap);

				if (logger.isDebugEnabled()) {
					logger.debug("structCompareCompositeDataLists: nodeRef1: " + nodeRef1 + " - nodeRef2: " + nodeRef2 + " pivotProperty: "
							+ pivotProperty);
					logger.trace(" comparisonMap: " + comparisonMap);
				}

				// get Properties
				Map<QName, String> properties1 = new TreeMap<>();
				Map<QName, String> properties2 = new TreeMap<>();
				for (CompareResultDataItem c : comparisonMap.values()) {

					if (c.isDifferent()) {
						if (operator.equals(StructCompareOperator.Equal)) {
							operator = StructCompareOperator.Modified;
						}
						if (pivotProperty.getLocalName().equals(c.getProperty().getLocalName())) {
							operator = StructCompareOperator.Replaced;
						} else {
							// we don't include pivot in properties
							properties1.put(c.getProperty(), c.getValues()[0]);
							properties2.put(c.getProperty(), c.getValues()[1]);
						}
					}
				}

				// removed
				if (nodeRef2 == null) {
					operator = StructCompareOperator.Removed;
				}

				// we display only changes
				if (!StructCompareOperator.Equal.equals(operator)) {

					StructCompareResultDataItem structComparison = new StructCompareResultDataItem(entityListType, c1.getDepthLevel(), operator,
							pivotProperty, nodeRef1, nodeRef2, properties1, properties2);
					strucComparisonList.add(structComparison);

					CompositeComparableItem tempCompositeItem1 = null;
					CompositeComparableItem tempCompositeItem2 = null;
					if (c1 instanceof CompositeComparableItem) {
						tempCompositeItem1 = (CompositeComparableItem) c1;
					}
					if (c2 instanceof CompositeComparableItem) {
						tempCompositeItem2 = (CompositeComparableItem) c2;
					}

					structCompareCompositeDataLists(entityListType, pivotProperty, strucComparisonList, tempCompositeItem1, tempCompositeItem2);
				}

			}
		}

		if (compositeItem2 != null) {
			for (String key : compositeItem2.getItemList().keySet()) {

				AbstractComparableItem c2 = compositeItem2.get(key);

				if ((compositeItem1 == null) || ((compositeItem1 != null) && (compositeItem1.get(key) == null))) {

					// get Properties
					Map<String, CompareResultDataItem> comparisonMap = new HashMap<>();
					compareNode(entityListType, null, null, null, c2.getNodeRef(), 2, 1, true, comparisonMap);

					Map<QName, String> properties1 = new HashMap<>();
					Map<QName, String> properties2 = new HashMap<>();
					for (Map.Entry<String, CompareResultDataItem> entry : comparisonMap.entrySet()) {
						CompareResultDataItem c = entry.getValue();
						// an added line only shows the values it has, not the properties set to nothing
						if (c.getValues()[1] != null) {
							properties2.put(c.getProperty(), c.getValues()[1]);
						}
					}

					if (logger.isDebugEnabled()) {
						logger.debug("structCompareCompositeDataLists: c2.getNodeRef(): " + c2.getNodeRef() + " pivotProperty: " + pivotProperty);
						logger.trace(" comparisonMap: " + comparisonMap);
					}

					StructCompareResultDataItem structComparison = new StructCompareResultDataItem(entityListType, c2.getDepthLevel(),
							StructCompareOperator.Added, pivotProperty, null, c2.getNodeRef(), properties1, properties2);
					strucComparisonList.add(structComparison);

					if (c2 instanceof CompositeComparableItem) {
						structCompareCompositeDataLists(entityListType, pivotProperty, strucComparisonList, null, (CompositeComparableItem) c2);
					}
				}
			}
		}

	}

	/**
	 * <p>compareNode.</p>
	 *
	 * @param dataListType a {@link org.alfresco.service.namespace.QName} object
	 * @param charactName a {@link java.lang.String} object
	 * @param privotKey a {@link java.lang.String} object
	 * @param nodeRef1 a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param nodeRef2 a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param nbEntities a int
	 * @param comparisonPosition a int
	 * @param isDataList a boolean
	 * @param comparisonMap a {@link java.util.Map} object
	 */
	protected void compareNode(QName dataListType, String charactName, String privotKey, NodeRef nodeRef1, NodeRef nodeRef2, int nbEntities,
			int comparisonPosition, boolean isDataList, Map<String, CompareResultDataItem> comparisonMap) {

		/*
		 * Compare properties
		 */

		PropertyFormats propertyFormats = PropertyFormats.forMode(FormatMode.COMP, false);
		Map<QName, Serializable> properties1 = nodeRef1 == null ? new TreeMap<>() : withoutEmptyCollections(nodeService.getProperties(nodeRef1));
		Map<QName, Serializable> properties2 = nodeRef2 == null ? new TreeMap<>() : withoutEmptyCollections(nodeService.getProperties(nodeRef2));
		for (Map.Entry<QName, Serializable> entry : properties1.entrySet()) {
			QName propertyQName = entry.getKey();

			if (isComparableProperty(propertyQName, isDataList)) {

				Serializable oValue1 = entry.getValue();
				Serializable oValue2 = null;

				if (properties2.containsKey(propertyQName)) {
					oValue2 = properties2.get(propertyQName);
				}

				compareValues(dataListType, charactName, privotKey, propertyQName, oValue1, oValue2, nbEntities, comparisonPosition, comparisonMap,
						propertyFormats);
			}
		}

		// look for properties2 that are not in properties1
		for (Map.Entry<QName, Serializable> entry : properties2.entrySet()) {
			QName propertyQName = entry.getKey();

			if (!properties1.containsKey(propertyQName) && isComparableProperty(propertyQName, isDataList)) {
				compareValues(dataListType, charactName, privotKey, propertyQName, null, entry.getValue(), nbEntities, comparisonPosition,
						comparisonMap, propertyFormats);
			}
		}

		/*
		 * Compare associations
		 */

		List<AssociationRef> associations1 = nodeRef1 == null ? new ArrayList<>()
				: nodeService.getTargetAssocs(nodeRef1, RegexQNamePattern.MATCH_ALL);
		List<AssociationRef> associations2 = nodeRef2 == null ? new ArrayList<>()
				: nodeService.getTargetAssocs(nodeRef2, RegexQNamePattern.MATCH_ALL);

		Map<QName, List<NodeRef>> associations1Sorted = new HashMap<>();
		Map<QName, List<NodeRef>> associations2Sorted = new HashMap<>();

		// load associations of nodeRef 1
		for (AssociationRef assocRef : associations1) {

			QName qName = assocRef.getTypeQName();
			NodeRef targetNodeRef = assocRef.getTargetRef();

			if (isComparableProperty(qName, isDataList)) {

				if (associations1Sorted.containsKey(qName)) {
					List<NodeRef> nodeRefs = associations1Sorted.get(qName);
					if (!nodeRefs.contains(assocRef.getTargetRef())) {
						nodeRefs.add(targetNodeRef);
					}
				} else {
					List<NodeRef> nodeRefs = new ArrayList<>();
					nodeRefs.add(targetNodeRef);
					associations1Sorted.put(qName, nodeRefs);
				}
			}
		}

		// load associations of nodeRef 2
		for (AssociationRef assocRef : associations2) {

			QName qName = assocRef.getTypeQName();
			NodeRef targetNodeRef = assocRef.getTargetRef();

			if (isComparableProperty(qName, isDataList)) {

				if (associations2Sorted.containsKey(qName)) {
					List<NodeRef> nodeRefs = associations2Sorted.get(qName);
					if (!nodeRefs.contains(assocRef.getTargetRef())) {
						nodeRefs.add(targetNodeRef);
					}
				} else {
					List<NodeRef> nodeRefs = new ArrayList<>();
					nodeRefs.add(targetNodeRef);
					associations2Sorted.put(qName, nodeRefs);
				}
			}
		}

		for (Map.Entry<QName, List<NodeRef>> entry : associations1Sorted.entrySet()) {
			QName propertyQName = entry.getKey();

			if (isComparableProperty(propertyQName, isDataList)) {

				List<NodeRef> nodeRefs1 = entry.getValue();
				List<NodeRef> nodeRefs2 = null;

				boolean isDifferent = false;
				if (associations2Sorted.containsKey(propertyQName)) {
					nodeRefs2 = associations2Sorted.get(propertyQName);
					isDifferent = !nodeRefs2.containsAll(nodeRefs1) || (nodeRefs1.size() != nodeRefs2.size());
				} else {
					isDifferent = true;
				}

				compareAssocs(dataListType, charactName, privotKey, propertyQName, nodeRefs1, nodeRefs2, nbEntities, comparisonPosition,
						comparisonMap, isDifferent);
			}
		}

		// look for properties2 that are not in properties1
		for (Map.Entry<QName, List<NodeRef>> entry : associations2Sorted.entrySet()) {
			QName propertyQName = entry.getKey();

			if (!associations1Sorted.containsKey(propertyQName) && isComparableProperty(propertyQName, isDataList)) {
				compareAssocs(dataListType, charactName, privotKey, propertyQName, null, entry.getValue(), nbEntities, comparisonPosition,
						comparisonMap, true);
			}
		}

	}

	/**
	 * <p>compareAssocs.</p>
	 *
	 * @param dataListType a {@link org.alfresco.service.namespace.QName} object
	 * @param charactName a {@link java.lang.String} object
	 * @param privotKey a {@link java.lang.String} object
	 * @param propertyQName a {@link org.alfresco.service.namespace.QName} object
	 * @param nodeRefs1 a {@link java.util.List} object
	 * @param nodeRefs2 a {@link java.util.List} object
	 * @param nbEntities a int
	 * @param comparisonPosition a int
	 * @param comparisonMap a {@link java.util.Map} object
	 * @param isDifferent a boolean
	 */
	private void compareAssocs(QName dataListType, String charactName, String privotKey, QName propertyQName, List<NodeRef> nodeRefs1,
			List<NodeRef> nodeRefs2, int nbEntities, int comparisonPosition, Map<String, CompareResultDataItem> comparisonMap, boolean isDifferent) {

		String strValue1 = null;
		String strValue2 = null;

		if (nodeRefs1 != null) {
			StringBuilder builder1 = new StringBuilder();
			for (NodeRef nodeRef : nodeRefs1) {
				if (builder1.length() > 0) {
					builder1.append(RepoConsts.LABEL_SEPARATOR);
				}
				builder1.append(attributeExtractorService.extractPropName(nodeRef));
			}
			if (builder1.length() > 0) {
				strValue1 = builder1.toString();
			}
		}

		if (nodeRefs2 != null) {
			StringBuilder builder2 = new StringBuilder();
			for (NodeRef nodeRef : nodeRefs2) {
				if (builder2.length() > 0) {
					builder2.append(RepoConsts.LABEL_SEPARATOR);
				}
				builder2.append(attributeExtractorService.extractPropName(nodeRef));
			}
			if (builder2.length() > 0) {
				strValue2 = builder2.toString();
			}
		}

		addComparisonDataItem(comparisonMap, dataListType, charactName, privotKey, propertyQName, strValue1, strValue2, nbEntities,
				comparisonPosition, isDifferent);
	}

	/**
	 * Drops the multi-valued properties saved as an empty list, so that they compare as an unset property.
	 *
	 * @param properties the node properties
	 * @return a copy of the properties without the empty collections
	 */
	static Map<QName, Serializable> withoutEmptyCollections(Map<QName, Serializable> properties) {
		Map<QName, Serializable> filtered = new TreeMap<>();
		for (Map.Entry<QName, Serializable> entry : properties.entrySet()) {
			if (!(entry.getValue() instanceof Collection<?> collection && collection.isEmpty())) {
				filtered.put(entry.getKey(), entry.getValue());
			}
		}
		return filtered;
	}

	/**
	 * <p>compareValues.</p>
	 *
	 * @param dataListType a {@link org.alfresco.service.namespace.QName} object
	 * @param charactName a {@link java.lang.String} object
	 * @param privotKey a {@link java.lang.String} object
	 * @param propertyQName a {@link org.alfresco.service.namespace.QName} object
	 * @param oValue1 a {@link java.io.Serializable} object
	 * @param oValue2 a {@link java.io.Serializable} object
	 * @param nbEntities a int
	 * @param comparisonPosition a int
	 * @param comparisonMap a {@link java.util.Map} object
	 * @param propertyFormats a {@link fr.becpg.config.format.PropertyFormats} object
	 */
	@SuppressWarnings("deprecation")
	private void compareValues(QName dataListType, String charactName, String privotKey, QName propertyQName, Serializable oValue1,
			Serializable oValue2, int nbEntities, int comparisonPosition, Map<String, CompareResultDataItem> comparisonMap,
			PropertyFormats propertyFormats) {

		PropertyDefinition propertyDef = dictionaryService.getProperty(propertyQName);
		boolean isDifferent = true;
		// some system properties are not found (versionDescription,
		// frozenModifier, etc...)
		if (propertyDef == null) {
			logger.debug("Property Def doesn't exists for: " + propertyQName);
			return;
		}

		// Are properties differents ?

		String strValue1 = attributeExtractorService.extractPropertyForReport(propertyDef, oValue1, propertyFormats, true);
		String strValue2 = attributeExtractorService.extractPropertyForReport(propertyDef, oValue2, propertyFormats, true);

		if (propertyDef.getDataType().toString().equals(DataTypeDefinition.DOUBLE.toString())
				|| propertyDef.getDataType().toString().equals(DataTypeDefinition.FLOAT.toString())
				|| propertyDef.getDataType().toString().equals(DataTypeDefinition.DATE.toString())
				|| propertyDef.getDataType().toString().equals(DataTypeDefinition.DATETIME.toString())
				|| propertyDef.getDataType().toString().equals(DataTypeDefinition.TEXT.toString())) {
			if (strValue1 == null) {
				strValue1 = "";
			}
			if (strValue2 == null) {
				strValue2 = "";
			}
			if (strValue1.trim().equals(strValue2.trim())) {
				isDifferent = false;
			}
		} else {
			if (oValue1 != null) {
				if (oValue1.equals(oValue2)) {
					isDifferent = false;
				}
			} else if (oValue2 == null) {
				isDifferent = false;
			}
		}

		addComparisonDataItem(comparisonMap, dataListType, charactName, privotKey, propertyQName, strValue1, strValue2, nbEntities,
				comparisonPosition, isDifferent);
	}

	/**
	 * <p>addComparisonDataItem.</p>
	 *
	 * @param comparisonMap a {@link java.util.Map} object
	 * @param dataListType a {@link org.alfresco.service.namespace.QName} object
	 * @param charactName a {@link java.lang.String} object
	 * @param pivotKey a {@link java.lang.String} object
	 * @param propertyQName a {@link org.alfresco.service.namespace.QName} object
	 * @param strValue1 a {@link java.lang.String} object
	 * @param strValue2 a {@link java.lang.String} object
	 * @param nbEntities a int
	 * @param comparisonPosition a int
	 * @param isDifferent a boolean
	 */
	protected void addComparisonDataItem(Map<String, CompareResultDataItem> comparisonMap, QName dataListType, String charactName, String pivotKey,
			QName propertyQName, String strValue1, String strValue2, int nbEntities, int comparisonPosition, boolean isDifferent) {

		String key = String.format("%s-%s-%s", dataListType, pivotKey, propertyQName);

		CompareResultDataItem comparisonDataItem = comparisonMap.get(key);

		if (comparisonDataItem == null) {
			String[] values = new String[nbEntities];
			values[0] = strValue1;
			logger.debug("nbEntities " + nbEntities + " comparisonPosition " + comparisonPosition);
			values[comparisonPosition] = strValue2;
			comparisonDataItem = new CompareResultDataItem(dataListType, charactName, pivotKey, propertyQName, values);
			comparisonMap.put(key, comparisonDataItem);
		} else {
			comparisonDataItem.getValues()[comparisonPosition] = strValue2;

		}

		if (isDifferent) {
			comparisonDataItem.setDifferent(isDifferent);
		}
	}

	/**
	 * Extracts the custom pivots for a type.
	 *
	 * These come from the spring property beCPG.comparison.pivots
	 *
	 * @param type
	 *            which type to lookup for pivots (ex: bcpg:compoList)
	 * @return the list (eventually empty) of pivots qnames for this type
	 */
	private List<QName> getPivotForComparison(QName type) {

		String shortName = type.getPrefixString();
		List<QName> res = new ArrayList<>();

		String customPivots = customPivots();
		
		if ((customPivots != null) && customPivots.contains(shortName)) {

			String[] pivots = {};
			String[] pivotTypesSplit = customPivots.split(",");

			for (String pivotType : pivotTypesSplit) {
				if (pivotType.contains(shortName)) {

					// example of custom pivot string:
					// bcpg:compoList|bcpg:compoListProduct;bcpg:instruction,bcpg:packagingList|bcpg:packagingListProduct

					pivots = pivotType.split(Pattern.quote("|"))[1].split("-");
				}
			}

			for (String pivot : pivots) {
				res.add(QName.createQName(pivot, namespaceService));
			}

		}

		if (res.isEmpty() && (entityDictionaryService.getDefaultPivotAssoc(type) != null)) {
			res.add(entityDictionaryService.getDefaultPivotAssoc(type));
		}

		return res;
	}

	/**
	 * Builds the key used to match a datalist item between the compared entities, from its pivot values
	 * and, for multi-level lists, the keys of its parent levels.
	 *
	 * @param node the datalist item
	 * @param pivotProperties the pivot properties or associations of the datalist type
	 * @return the matching key, empty when the item has no pivot value
	 */
	String getKeyFromPivots(NodeRef node, List<QName> pivotProperties) {
		return getKeyFromPivots(node, pivotProperties, new HashSet<>());
	}

	private String getKeyFromPivots(NodeRef node, List<QName> pivotProperties, Set<NodeRef> visitedNodeRefs) {
		logger.debug("getKeyFromPivots, node = " + node);
		visitedNodeRefs.add(node);
		StringBuilder builder = new StringBuilder(extractPivotValues(node, pivotProperties));

		NodeRef parentNodeRef = getParentLevel(node);
		if (parentNodeRef != null) {
			if (visitedNodeRefs.contains(parentNodeRef)) {
				logger.warn("Cycle detected in parent level hierarchy of " + node + ", ignoring parent " + parentNodeRef);
			} else {
				appendKeyPart(builder, getKeyFromPivots(parentNodeRef, pivotProperties, visitedNodeRefs));
			}
		}

		String res = builder.toString();
		logger.debug("getKeyFromPivots, res = " + res);

		return res;
	}

	private String extractPivotValues(NodeRef node, List<QName> pivotProperties) {
		StringBuilder builder = new StringBuilder();

		for (QName pivot : pivotProperties) {
			Object value = null;
			if (dictionaryService.getProperty(pivot) != null) {
				value = nodeService.getProperty(node, pivot);
			} else {
				NodeRef targetAssoc = associationService.getTargetAssoc(node, pivot);
				value = (targetAssoc != null) ? extractPivot(targetAssoc,pivot) : "null";
			}
			appendKeyPart(builder, String.valueOf(value));
		}

		return builder.toString();
	}

	private NodeRef getParentLevel(NodeRef node) {
		if (nodeService.hasAspect(node, BeCPGModel.ASPECT_DEPTH_LEVEL)) {
			return (NodeRef) nodeService.getProperty(node, BeCPGModel.PROP_PARENT_LEVEL);
		}
		return null;
	}

	private static void appendKeyPart(StringBuilder builder, String keyPart) {
		if (builder.length() > 0) {
			builder.append('|');
		}
		builder.append(keyPart);
	}

	/**
	 * <p>extractPivot.</p>
	 *
	 * @param targetAssoc a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param pivot a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link java.lang.Object} object
	 */
	protected Object extractPivot(NodeRef targetAssoc, QName pivot) {
		if(PLMModel.ASSOC_ILL_GRP.equals(pivot) && targetAssoc!=null) {
			return attributeExtractorService.extractPropName(targetAssoc);
		}
		
		return targetAssoc;
	}

	@Override
	/** {@inheritDoc} */
	public boolean isComparableProperty(QName qName, boolean isDataList) {

		boolean isComparable = true;

		if (qName.equals(ContentModel.PROP_NODE_REF) || qName.equals(ContentModel.PROP_NODE_DBID) || qName.equals(ContentModel.PROP_NODE_UUID)
				|| qName.equals(ContentModel.PROP_STORE_IDENTIFIER) || qName.equals(ContentModel.PROP_STORE_NAME)
				|| qName.equals(ContentModel.PROP_STORE_PROTOCOL) || qName.equals(ContentModel.PROP_CONTENT)
				|| qName.equals(ContentModel.PROP_AUTO_VERSION) || qName.equals(ContentModel.PROP_AUTO_VERSION_PROPS)
				|| qName.equals(ContentModel.ASSOC_ORIGINAL) || qName.equals(ForumModel.PROP_COMMENT_COUNT) ||
				// system properties
				qName.equals(BeCPGModel.PROP_PARENT_LEVEL) || qName.equals(BeCPGModel.PROP_START_EFFECTIVITY)
				|| qName.equals(BeCPGModel.PROP_END_EFFECTIVITY) || qName.equals(ReportModel.PROP_REPORT_ENTITY_GENERATED)
				|| qName.equals(ReportModel.ASSOC_REPORTS) || qName.equals(BeCPGModel.PROP_VERSION_LABEL) || qName.equals(BeCPGModel.PROP_COLOR)
				|| qName.equals(BeCPGModel.PROP_ENTITY_SCORE) || qName.equals(PLMModel.PROP_COMPARE_WITH_DYN_COLUMN)
				|| qName.getLocalName().contains("ErrorLog") || qName.equals(ContentModel.PROP_IS_INDEXED)
				|| qName.equals(ContentModel.PROP_IS_CONTENT_INDEXED) || qName.equals(PLMModel.PROP_NUTRIENT_PROFILING_DETAILS)
				|| qName.equals(PLMModel.PROP_ECO_SCORE_DETAILS)
				|| qName.equals(PLMModel.PROP_ILL_LOG_VALUE)) {

			isComparable = false;
		}

		if (isDataList && isComparable) {
			if (qName.equals(ContentModel.PROP_NAME) || qName.equals(ContentModel.PROP_CREATOR) || qName.equals(ContentModel.PROP_CREATED)
					|| qName.equals(ContentModel.PROP_MODIFIER) || qName.equals(ContentModel.PROP_MODIFIED) || qName.equals(BeCPGModel.PROP_SORT)
					|| qName.equals(PLMModel.PROP_NUTLIST_ROUNDED_VALUE) || qName.equals(PLMModel.PROP_NUTLIST_PREPARED_ROUNDED_VALUE)

			) {

				isComparable = false;
			}
		}

		return isComparable;
	}

	/** {@inheritDoc} */
	@Override
	public boolean applyTo(QName entityType) {
		return false;
	}

}
