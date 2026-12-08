/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ScorableEntity;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.product.formulation.score.PpwrSubstanceCalculator.Packaging;
import fr.becpg.repo.product.formulation.score.PpwrSubstanceCalculator.Status;
import fr.becpg.repo.product.formulation.score.PpwrSubstanceCalculator.Verdict;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoreResultWriter;
import fr.becpg.repo.score.ScoredEntity;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Checks packaging compliance with the PPWR substances of concern rules (regulation (EU)
 * 2025/40, article 5) on the finished product.
 *
 * <p>The claim codes and their scopes are read from the thresholds of the score definition
 * (see {@link PpwrSubstanceTable}) and evaluated by {@link PpwrSubstanceCalculator}: this
 * plugin only collects the packagings from {@link PackagingElementCollector}, reads their
 * claim lists from the repository, publishes the score breakdown and raises requirements.</p>
 *
 * <p>The score value is the number of explicitly refused {@code (packaging, claim)} pairs;
 * its class is {@value #CLASS_FAILING} if any pair is refused, {@value #CLASS_COMPLIANT}
 * when at least one pair was checked and none is refused, and unpublished otherwise. Each
 * refused pair raises a forbidden requirement and each unstated pair raises a tolerated
 * requirement (data type {@link RequirementDataType#Packaging}).</p>
 *
 * @author matthieu
 */
@Service("ppwrSubstances")
public class PpwrSubstances implements ScoreCalculatingPlugin {

	/** Constant <code>SCORE_CODE="PPWRSUBSTANCES"</code> */
	public static final String SCORE_CODE = "PPWRSUBSTANCES";

	/** Prefix of score breakdown parts and steps, named after {@link Status} */
	public static final String PART_PREFIX = "PPWRSUBSTANCES_";

	/** Class of a compliant product or declared claim */
	public static final String CLASS_COMPLIANT = PpwrSubstanceCalculator.CLASS_COMPLIANT;

	/** Class of a non-compliant product or refused claim */
	public static final String CLASS_FAILING = PpwrSubstanceCalculator.CLASS_FAILING;

	/** Requirement message key when a claim is explicitly refused on a packaging */
	public static final String MESSAGE_NOT_DECLARED = "message.formulate.ppwr.substances.notDeclared";

	/** Requirement message key when a claim is missing or not stated on a packaging */
	public static final String MESSAGE_NOT_STATED = "message.formulate.ppwr.substances.notStated";

	private static final String LABEL_SEPARATOR = " - ";

	private static final String NO_NAME = "";

	private final ScoreDefinitionService scoreDefinitionService;

	private final ScoreResultWriter scoreResultWriter;

	private final NodeService nodeService;

	private final AlfrescoRepository<ProductData> alfrescoRepository;

	private final PackagingElementCollector packagingElementCollector;

	private record CheckContext(ScoreDefinitionItem definition, PpwrSubstanceTable table, Map<String, NodeRef> packagingRefs,
			Map<String, NodeRef> claimRefs) {
	}

	/**
	 * Creates the PPWR substances score plugin.
	 *
	 * @param scoreDefinitionService loads the {@value #SCORE_CODE} score definition
	 * @param scoreResultWriter publishes the computed score on the entity
	 * @param nodeService reads characteristic codes and names from the repository
	 * @param alfrescoRepository loads packaging entities to read their claim lists
	 * @param packagingElementCollector lists the packaging elements of a product
	 */
	@Autowired
	public PpwrSubstances(ScoreDefinitionService scoreDefinitionService, ScoreResultWriter scoreResultWriter,
			@Qualifier("nodeService") NodeService nodeService,
			@Qualifier("alfrescoRepository") AlfrescoRepository<ProductData> alfrescoRepository,
			PackagingElementCollector packagingElementCollector) {
		this.scoreDefinitionService = scoreDefinitionService;
		this.scoreResultWriter = scoreResultWriter;
		this.nodeService = nodeService;
		this.alfrescoRepository = alfrescoRepository;
		this.packagingElementCollector = packagingElementCollector;
	}

	/** {@inheritDoc} */
	@Override
	public boolean accept(ScorableEntity scorableEntity) {
		return scorableEntity instanceof ProductData;
	}

	/** {@inheritDoc} */
	@Override
	public String getCode() {
		return SCORE_CODE;
	}

	/** {@inheritDoc} */
	@Override
	public boolean formulateScore(ScorableEntity scorableEntity) {
		if (!(scorableEntity instanceof ScoredEntity scoredEntity) || !(scorableEntity instanceof ProductData product)) {
			return true;
		}

		Optional<ScoreDefinitionItem> definition = scoreDefinitionService.findByCode(SCORE_CODE, null);
		if (definition.isEmpty() || scoreResultWriter.listedVersions(scoredEntity, SCORE_CODE).isEmpty()) {
			return true;
		}

		PpwrSubstanceTable table = PpwrSubstanceTable.of(definition.get());
		if (table.isEmpty()) {
			return true;
		}

		evaluateAndPublish(product, scoredEntity, definition.get(), table);
		return true;
	}

	/**
	 * {@inheritDoc}
	 *
	 * The score is published by the plugin itself, once its threshold rules are read.
	 */
	@Override
	public Optional<ScoreContext> getScoreContext(ScorableEntity scorableEntity) {
		return Optional.empty();
	}

	private void evaluateAndPublish(ProductData product, ScoredEntity scoredEntity, ScoreDefinitionItem definition, PpwrSubstanceTable table) {
		List<PackagingElement> elements = packagingElementCollector.elementsOf(product);
		if (elements.isEmpty()) {
			return;
		}

		Map<String, NodeRef> packagingRefs = new LinkedHashMap<>();
		Map<String, NodeRef> claimRefs = new HashMap<>();
		List<Packaging> packagings = readPackagings(elements, packagingRefs, claimRefs);
		List<Verdict> verdicts = new PpwrSubstanceCalculator(table).verdictsOf(packagings);

		Optional<String> scoreClass = PpwrSubstanceCalculator.scoreClassOf(verdicts);
		if (scoreClass.isPresent()) {
			CheckContext checkContext = new CheckContext(definition, table, packagingRefs, claimRefs);
			scoreResultWriter.write(scoredEntity, buildContext(verdicts, scoreClass.get(), checkContext));
			addRequirements(product, verdicts, checkContext);
		}
	}

	private List<Packaging> readPackagings(List<PackagingElement> elements, Map<String, NodeRef> packagingRefs, Map<String, NodeRef> claimRefs) {
		Map<NodeRef, Boolean> contactByPackaging = contactByPackaging(elements);
		List<Packaging> packagings = new ArrayList<>(contactByPackaging.size());
		for (Map.Entry<NodeRef, Boolean> entry : contactByPackaging.entrySet()) {
			NodeRef packagingRef = entry.getKey();
			String id = packagingRef.toString();
			packagingRefs.put(id, packagingRef);
			ProductData packaging = alfrescoRepository.findOne(packagingRef);
			String name = packagingName(packaging, packagingRef);
			Map<String, String> claims = readClaims(packaging, claimRefs);
			packagings.add(new Packaging(id, name, entry.getValue(), claims));
		}
		return packagings;
	}

	private Map<NodeRef, Boolean> contactByPackaging(List<PackagingElement> elements) {
		Map<NodeRef, Boolean> contactByPackaging = new LinkedHashMap<>();
		for (PackagingElement element : elements) {
			if (element.source() != null) {
				contactByPackaging.merge(element.source(), element.foodContact(), Boolean::logicalOr);
			}
		}
		return contactByPackaging;
	}

	private Map<String, String> readClaims(ProductData packaging, Map<String, NodeRef> claimRefs) {
		Map<String, String> claims = new HashMap<>();
		if ((packaging == null) || (packaging.getLabelClaimList() == null)) {
			return claims;
		}
		for (LabelClaimListDataItem item : packaging.getLabelClaimList()) {
			recordClaim(item, claims, claimRefs);
		}
		return claims;
	}

	private void recordClaim(LabelClaimListDataItem item, Map<String, String> claims, Map<String, NodeRef> claimRefs) {
		if ((item == null) || (item.getLabelClaim() == null)) {
			return;
		}
		String code = claimCode(item.getLabelClaim());
		if (code == null) {
			return;
		}
		claimRefs.putIfAbsent(code, item.getLabelClaim());
		if (claims.containsKey(code)) {
			claims.put(code, PpwrSubstanceCalculator.mergeClaimValue(claims.get(code), item.getLabelClaimValue()));
		} else {
			claims.put(code, item.getLabelClaimValue());
		}
	}

	private ScoreContext buildContext(List<Verdict> verdicts, String scoreClass, CheckContext checkContext) {
		ScoreContext context = newContext(checkContext.definition());
		Map<Status, Integer> counts = countByStatus(verdicts);

		for (Map.Entry<Status, Integer> count : counts.entrySet()) {
			context.getParts().add(new ScorePart(partCode(count.getKey())).withValue(count.getValue().doubleValue(), null)
					.withScoreClass(classOf(count.getKey())));
		}
		for (Verdict verdict : verdicts) {
			context.getSteps().add(toStep(verdict, checkContext));
		}

		context.setValue((double) counts.getOrDefault(Status.REFUSED, 0));
		context.setScoreClass(scoreClass);

		return context;
	}

	private ScoreContext newContext(ScoreDefinitionItem definition) {
		ScoreContext context = new ScoreContext();

		context.setCode(SCORE_CODE);
		context.setVersion(definition.getVersion());
		context.setScale(definition.getScale());
		context.setRange(definition.getRange());

		return context;
	}

	private Map<Status, Integer> countByStatus(List<Verdict> verdicts) {
		Map<Status, Integer> counts = new EnumMap<>(Status.class);
		for (Verdict verdict : verdicts) {
			counts.merge(verdict.status(), 1, Integer::sum);
		}
		return counts;
	}

	private ScorePart toStep(Verdict verdict, CheckContext checkContext) {
		String label = stepLabel(verdict.packagingName(), claimLabel(verdict.claimCode(), checkContext));
		return new ScorePart(partCode(verdict.status())).withLabel(label).withScoreClass(classOf(verdict.status()))
				.withCriterion(verdict.claimCode());
	}

	private String partCode(Status status) {
		return PART_PREFIX + status.name();
	}

	private String classOf(Status status) {
		return switch (status) {
		case DECLARED -> CLASS_COMPLIANT;
		case REFUSED -> CLASS_FAILING;
		case NOT_STATED -> null;
		};
	}

	private void addRequirements(ProductData product, List<Verdict> verdicts, CheckContext checkContext) {
		if (product.getReqCtrlList() == null) {
			product.setReqCtrlList(new ArrayList<>());
		}
		for (Verdict verdict : verdicts) {
			requirementOf(verdict, checkContext).ifPresent(product.getReqCtrlList()::add);
		}
	}

	private Optional<RequirementListDataItem> requirementOf(Verdict verdict, CheckContext checkContext) {
		String packagingName = Optional.ofNullable(verdict.packagingName()).orElse(NO_NAME);
		String label = claimLabel(verdict.claimCode(), checkContext);

		Optional<RequirementListDataItem> requirement = switch (verdict.status()) {
		case REFUSED -> Optional.of(RequirementListDataItem.forbidden().withMessage(message(MESSAGE_NOT_DECLARED, packagingName, label)));
		case NOT_STATED -> Optional.of(RequirementListDataItem.tolerated().withMessage(message(MESSAGE_NOT_STATED, packagingName, label)));
		case DECLARED -> Optional.empty();
		};

		NodeRef packagingRef = checkContext.packagingRefs().get(verdict.packagingId());
		requirement.ifPresent(item -> item.ofDataType(RequirementDataType.Packaging).addSource(packagingRef));
		return requirement;
	}

	/**
	 * Builds the message of a requirement in every language of the repository. A subclass may
	 * serve it from elsewhere.
	 *
	 * @param key the key of the message
	 * @param arguments its arguments
	 * @return the message
	 */
	protected MLText message(String key, Object... arguments) {
		return MLTextHelper.getI18NMessage(key, arguments);
	}

	/**
	 * Resolves the display label of a claim characteristic, falling back to the threshold
	 * description and then to the claim code itself.
	 *
	 * @param claimCode the code of the claim
	 * @param checkContext lookup context for the current formulation
	 * @return a non-null display label
	 */
	private String claimLabel(String claimCode, CheckContext checkContext) {
		NodeRef claimRef = checkContext.claimRefs().computeIfAbsent(claimCode, this::findClaim);
		if (claimRef != null) {
			String name = charactNameOf(claimRef);
			if (name != null) {
				return name;
			}
		}
		return checkContext.table().labelOf(claimCode).orElse(claimCode);
	}

	/**
	 * Finds the label claim characteristic of a code that no packaging of the product carries,
	 * so that its name is shown in the language of the user.
	 *
	 * @param claimCode the code of the claim
	 * @return the claim characteristic, or {@code null} when the repository has none
	 */
	protected NodeRef findClaim(String claimCode) {
		return BeCPGQueryBuilder.createQuery().ofType(PLMModel.TYPE_LABEL_CLAIM).andPropEquals(PLMModel.PROP_LABEL_CLAIM_CODE, claimCode).inDB()
				.singleValue();
	}

	/**
	 * Reads the code identifying a label claim characteristic in the repository.
	 *
	 * @param claim a label claim characteristic node reference
	 * @return the trimmed claim code, or {@code null} when missing or blank
	 */
	protected String claimCode(NodeRef claim) {
		String code = (String) nodeService.getProperty(claim, PLMModel.PROP_LABEL_CLAIM_CODE);
		return (code == null) || code.isBlank() ? null : code.trim();
	}

	private String charactNameOf(NodeRef node) {
		Serializable name = nodeService.getProperty(node, BeCPGModel.PROP_CHARACT_NAME);
		if ((name != null) && !name.toString().isBlank()) {
			return name.toString();
		}
		return nameOf(node);
	}

	private String packagingName(ProductData packaging, NodeRef packagingRef) {
		if ((packaging != null) && (packaging.getName() != null) && !packaging.getName().isBlank()) {
			return packaging.getName();
		}
		return Optional.ofNullable(nameOf(packagingRef)).orElse(NO_NAME);
	}

	private String nameOf(NodeRef node) {
		if (node == null) {
			return null;
		}
		Serializable name = nodeService.getProperty(node, ContentModel.PROP_NAME);
		return (name != null) && !name.toString().isBlank() ? name.toString() : null;
	}

	private String stepLabel(String packagingName, String claimLabel) {
		List<String> halves = new ArrayList<>();
		if ((packagingName != null) && !packagingName.isBlank()) {
			halves.add(packagingName);
		}
		if ((claimLabel != null) && !claimLabel.isBlank()) {
			halves.add(claimLabel);
		}
		return halves.isEmpty() ? null : String.join(LABEL_SEPARATOR, halves);
	}
}
