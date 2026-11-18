package fr.becpg.test.repo.product;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import org.alfresco.repo.version.common.VersionUtil;
import org.alfresco.service.cmr.lock.LockService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.version.Version;
import org.alfresco.service.cmr.version.VersionHistory;
import org.alfresco.service.cmr.version.VersionService;
import org.alfresco.service.cmr.version.VersionType;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;


import fr.becpg.model.BeCPGModel;
import fr.becpg.model.ECMModel;
import fr.becpg.repo.entity.EntityFormatService;
import fr.becpg.repo.entity.version.EntityVersionService;
import fr.becpg.repo.entity.version.WUsedImpact;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.SemiFinishedProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.test.PLMBaseTestCase;

public class ImpactedVersionProductIT extends PLMBaseTestCase {
	
	@Autowired
	private EntityVersionService entityVersionService;
	
	@Autowired
	private VersionService versionService;
	
	@Autowired
	private EntityFormatService entityFormatService;
	
	@Autowired
	private LockService lockService;
	
	private static final Log logger = LogFactory.getLog(ImpactedVersionProductIT.class);

	private static final String COMPO_LIST_PRODUCT = "bcpg:compoListProduct";
	
	@Test
	public void testInitialVersionLabels() throws InterruptedException {
		
		final NodeRef RM = inWriteTx(() -> {
			
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("MP version test");
			
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			
			return alfrescoRepository.save(rawMaterial).getNodeRef();
			
		});
		
		assertNotNull(RM);
		
		final NodeRef SF1 = inWriteTx(() -> {
			
			SemiFinishedProductData semiFinished = new SemiFinishedProductData();
			semiFinished.setName("SF1 version test");
			
			semiFinished.setParentNodeRef(getTestFolderNodeRef());
			
			List<CompoListDataItem> compoList = new ArrayList<>();

			CompoListDataItem child1 = CompoListDataItem.build().withParent(null).withQty(3d).withQtyUsed(0d).withUnit(ProductUnit.kg).withLossPerc(0d).withDeclarationType(DeclarationType.Omit).withProduct(RM);
			compoList.add(child1);

			semiFinished.getCompoListView().setCompoList(compoList);		
			
			return alfrescoRepository.save(semiFinished).getNodeRef();
			
		});
		
		assertNotNull(SF1);
		
		final NodeRef SF2 = inWriteTx(() -> {
			
			SemiFinishedProductData semiFinished = new SemiFinishedProductData();
			semiFinished.setName("SF2 version test");
			
			semiFinished.setParentNodeRef(getTestFolderNodeRef());
			
			List<CompoListDataItem> compoList = new ArrayList<>();
			
			CompoListDataItem child1 = CompoListDataItem.build().withParent(null).withQty(3d).withQtyUsed(0d).withUnit(ProductUnit.kg).withLossPerc(0d).withDeclarationType(DeclarationType.Omit).withProduct(RM);
			compoList.add(child1);
			
			semiFinished.getCompoListView().setCompoList(compoList);		
			
			return alfrescoRepository.save(semiFinished).getNodeRef();
			
		});
		
		assertNotNull(SF2);
		
		final NodeRef SF3 = inWriteTx(() -> {
			
			SemiFinishedProductData semiFinished = new SemiFinishedProductData();
			semiFinished.setName("SF3 version test");
			
			semiFinished.setParentNodeRef(getTestFolderNodeRef());
			
			return alfrescoRepository.save(semiFinished).getNodeRef();
			
		});
		
		assertNotNull(SF3);
		
		final NodeRef FP = inWriteTx(() -> {
			
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("FP version test");
			
			finishedProduct.setParentNodeRef(getTestFolderNodeRef());
			
			List<CompoListDataItem> compoList = new ArrayList<>();

			CompoListDataItem child1 = CompoListDataItem.build().withParent(null).withQty(3d).withQtyUsed(0d).withUnit(ProductUnit.kg).withLossPerc(0d).withDeclarationType(DeclarationType.Omit).withProduct(SF1);
			compoList.add(child1);
			CompoListDataItem child2 = CompoListDataItem.build().withParent(null).withQty(3d).withQtyUsed(0d).withUnit(ProductUnit.kg).withLossPerc(0d).withDeclarationType(DeclarationType.Omit).withProduct(SF2);
			compoList.add(child2);
			CompoListDataItem child3 = CompoListDataItem.build().withParent(null).withQty(3d).withQtyUsed(0d).withUnit(ProductUnit.kg).withLossPerc(0d).withDeclarationType(DeclarationType.Omit).withProduct(SF3);
			compoList.add(child3);

			finishedProduct.getCompoListView().setCompoList(compoList);			
			
			return alfrescoRepository.save(finishedProduct).getNodeRef();
			
		});
		
		assertNotNull(FP);
		
		inWriteTx(() -> {
			NodeRef destNodeRef = nodeService.getPrimaryParent(RM).getParentRef();
			NodeRef branchNodeRef = entityVersionService.createBranch(RM, destNodeRef);
			entityVersionService.mergeBranch(branchNodeRef, RM, VersionType.MAJOR, "test merge", true, false);
			entityVersionService.impactWUsed(RM, VersionType.MAJOR, "test merge", null);
			return null;
		});
		
		
		checkVersion(FP, "1.0", SF1, "1.0");
		checkVersion(FP, "1.0", SF2, "1.0");
		checkVersion(SF1, "1.0", RM, "1.0");
		checkVersion(SF2, "1.0", RM, "1.0");
		
		inWriteTx(() -> {
			
			NodeRef destNodeRef = nodeService.getPrimaryParent(RM).getParentRef();
			
			NodeRef branchNodeRef = entityVersionService.createBranch(RM, destNodeRef);
			
			entityVersionService.mergeBranch(branchNodeRef, RM, VersionType.MINOR, "test merge", true, false);
			
			entityVersionService.impactWUsed(RM, VersionType.MINOR, "test merge", null);
			
			return null;
		});
		
		checkVersion(FP, "2.0", SF1, "2.0");
		checkVersion(FP, "2.0", SF2, "2.0");
		checkVersion(FP, "2.0", SF3, null);
		checkVersion(SF1, "2.0", RM, "2.0");
		checkVersion(SF2, "2.0", RM, "2.0");
	}

	private void checkVersion(final NodeRef parentProduct, String parentVersion, final NodeRef componentProduct, String componentVersion) throws InterruptedException {
		
		NodeRef versionNodeRef = waitForVersion(parentProduct, parentVersion);
		
		assertNotNull(versionNodeRef);
		String entity = entityFormatService.getEntityData(versionNodeRef);
		assertNotNull(entity);
		JSONObject jsonEntity = new JSONObject(entity);
		JSONArray compoList = jsonEntity.getJSONObject("entity").getJSONObject("datalists").getJSONArray("bcpg:compoList");
		
		boolean check = false;
		
		for (int j = 0; j < compoList.length(); j++) {
			JSONObject compoElt = compoList.getJSONObject(j);
			
			JSONObject compoListProduct = compoElt.getJSONObject("attributes").getJSONObject("bcpg:compoListProduct");
			
			if (compoListProduct.getString("id").equals(componentProduct.getId())) {
				check = true;
				if (componentVersion != null) {
					assertEquals(componentVersion, compoListProduct.getString("version"));
				} else {
					assertFalse(compoListProduct.has("vesion"));
				}
				break;
			}
		}
		
		assertTrue(check);
		
		int i = 0;
		
		boolean aspectsRemoved = false;
		
		while (!aspectsRemoved && i < 60) {
			i++;
			Thread.sleep(1000);
			logger.debug("waiting for unclocking...");
			
			aspectsRemoved = inWriteTx(() -> {
				
				return !lockService.isLocked(parentProduct) &&!lockService.isLocked(componentProduct) && !nodeService.hasAspect(parentProduct, ECMModel.ASPECT_CHANGE_ORDER) && !nodeService.hasAspect(componentProduct, ECMModel.ASPECT_CHANGE_ORDER);
				
			});
		}
		
		assertTrue(aspectsRemoved);
	}

	private NodeRef waitForVersion(final NodeRef product, String versionLabel) throws InterruptedException {
		NodeRef versionNodeRef = null;
		int i = 0;
		while (versionNodeRef == null && i < 50) {
			Thread.sleep(1000);
			logger.debug("waiting for version created...");
			i++;
			versionNodeRef = inWriteTx(() -> {
				VersionHistory versionHistory = versionService.getVersionHistory(product);
				if (versionHistory != null) {
					Version version = versionHistory.getVersion(versionLabel);
					if (version != null) {
						return VersionUtil.convertNodeRef(version.getFrozenStateNodeRef());
					}
				}
				return null;
			});
			
		}
		return versionNodeRef;
	}
	
	@Test
	public void testEffectivityDate() throws InterruptedException {
		
		final NodeRef RM = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("MP effectivity version test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		
		assertNotNull(RM);
		
		final NodeRef FP = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("FP effectivity version test");
			finishedProduct.setParentNodeRef(getTestFolderNodeRef());
			List<CompoListDataItem> compoList = new ArrayList<>();
			CompoListDataItem child1 = CompoListDataItem.build().withParent(null).withQty(3d).withQtyUsed(0d).withUnit(ProductUnit.kg).withLossPerc(0d).withDeclarationType(DeclarationType.Omit).withProduct(RM);
			compoList.add(child1);
			finishedProduct.getCompoListView().setCompoList(compoList);			
			return alfrescoRepository.save(finishedProduct).getNodeRef();
		});
		
		assertNotNull(FP);
		
		Calendar calendarPlusTwoDays = Calendar.getInstance();
		calendarPlusTwoDays.add(Calendar.DATE, 2);
		
		inWriteTx(() -> {
			NodeRef destNodeRef = nodeService.getPrimaryParent(RM).getParentRef();
			NodeRef branchNodeRef = entityVersionService.createBranch(RM, destNodeRef);
			entityVersionService.mergeBranch(branchNodeRef, RM, VersionType.MAJOR, "test merge", true, false);
			entityVersionService.impactWUsed(RM, VersionType.MAJOR, "test merge", calendarPlusTwoDays.getTime());
			return null;
		});
		
		NodeRef initialVersionFP = waitForVersion(FP, "1.0");
		
		inReadTx(() -> {
			Date initialEffectiveDate = (Date) nodeService.getProperty(initialVersionFP, BeCPGModel.PROP_END_EFFECTIVITY);
			Calendar cal = Calendar.getInstance();
			cal.setTime(initialEffectiveDate);
			assertEquals(cal.get(Calendar.DAY_OF_MONTH), calendarPlusTwoDays.get(Calendar.DAY_OF_MONTH));
			return null;
		});
		
		waitForVersion(FP, "2.0");
		
		inReadTx(() -> {
			Date effectiveDate = (Date) nodeService.getProperty(FP, BeCPGModel.PROP_START_EFFECTIVITY);
			Calendar cal = Calendar.getInstance();
			cal.setTime(effectiveDate);
			assertEquals(cal.get(Calendar.DAY_OF_MONTH), calendarPlusTwoDays.get(Calendar.DAY_OF_MONTH));
			return null;
		});
	}
	

	/**
	 * Merging a packaging with impact on its where used, propagated through the composition: the finished product
	 * using the semi finished product packed with it gets a new version (#33403).
	 */
	@Test
	public void testMergeImpactPropagatedThroughSelectedList() throws InterruptedException {
		PackagingUsage usage = createPackagingUsage("manual");

		inWriteTx(() -> {
			NodeRef destNodeRef = nodeService.getPrimaryParent(usage.packaging()).getParentRef();
			NodeRef branchNodeRef = entityVersionService.createBranch(usage.packaging(), destNodeRef);
			entityVersionService.mergeBranch(branchNodeRef, usage.packaging(), VersionType.MAJOR, "test merge", true, false);
			entityVersionService.impactWUsed(new WUsedImpact(usage.packaging(), VersionType.MAJOR, "test merge", null, List.of(COMPO_LIST_PRODUCT)));
			return null;
		});

		checkVersion(usage.finishedProduct(), "1.0", usage.semiFinishedProduct(), "1.0");
	}

	/**
	 * Same propagation for an automatic merge, whose propagation lists are read on the branch before it is merged and
	 * deleted (#33403).
	 */
	@Test
	public void testAutoMergeImpactPropagatedThroughSelectedList() throws InterruptedException {
		PackagingUsage usage = createPackagingUsage("auto");

		inWriteTx(() -> {
			NodeRef destNodeRef = nodeService.getPrimaryParent(usage.packaging()).getParentRef();
			NodeRef branchNodeRef = entityVersionService.createBranch(usage.packaging(), destNodeRef);
			nodeService.setAssociations(branchNodeRef, BeCPGModel.ASSOC_AUTO_MERGE_TO, List.of(usage.packaging()));
			nodeService.setProperty(branchNodeRef, BeCPGModel.PROP_AUTO_MERGE_VERSIONTYPE, VersionType.MAJOR.toString());
			nodeService.setProperty(branchNodeRef, BeCPGModel.PROP_AUTO_MERGE_IMPACTWUSED, true);
			nodeService.setProperty(branchNodeRef, BeCPGModel.PROP_AUTO_MERGE_IMPACTWUSED_ASSOCS, new ArrayList<>(List.of(COMPO_LIST_PRODUCT)));
			entityVersionService.mergeBranch(branchNodeRef, null);
			return null;
		});

		checkVersion(usage.finishedProduct(), "1.0", usage.semiFinishedProduct(), "1.0");
	}

	private record PackagingUsage(NodeRef packaging, NodeRef semiFinishedProduct, NodeRef finishedProduct) {
	}

	private PackagingUsage createPackagingUsage(String suffix) {
		final NodeRef packaging = inWriteTx(() -> {
			PackagingMaterialData packagingMaterial = new PackagingMaterialData();
			packagingMaterial.setName("PM propagation test " + suffix);
			packagingMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(packagingMaterial).getNodeRef();
		});

		final NodeRef semiFinishedProduct = inWriteTx(() -> {
			SemiFinishedProductData semiFinished = new SemiFinishedProductData();
			semiFinished.setName("SF propagation test " + suffix);
			semiFinished.setParentNodeRef(getTestFolderNodeRef());
			List<PackagingListDataItem> packagingList = new ArrayList<>();
			packagingList.add(PackagingListDataItem.build().withQty(1d).withUnit(ProductUnit.P).withPkgLevel(PackagingLevel.Primary)
					.withProduct(packaging));
			semiFinished.getPackagingListView().setPackagingList(packagingList);
			return alfrescoRepository.save(semiFinished).getNodeRef();
		});

		final NodeRef finishedProduct = inWriteTx(() -> {
			FinishedProductData finished = new FinishedProductData();
			finished.setName("FP propagation test " + suffix);
			finished.setParentNodeRef(getTestFolderNodeRef());
			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withParent(null).withQty(3d).withQtyUsed(0d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Omit).withProduct(semiFinishedProduct));
			finished.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.save(finished).getNodeRef();
		});

		return new PackagingUsage(packaging, semiFinishedProduct, finishedProduct);
	}
}
