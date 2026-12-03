/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.EnumMap;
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
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.product.formulation.score.PpwrRecycledContentCalculator.Status;
import fr.becpg.repo.product.formulation.score.PpwrRecycledContentCalculator.Verdict;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoreResultWriter;
import fr.becpg.repo.score.ScoredEntity;
import fr.becpg.repo.score.data.ScoreDefinitionItem;

/**
 * Checks the minimum recycled content of the plastic packaging of a product under the PPWR,
 * regulation (EU) 2025/40, applicable from 2030.
 *
 * <p>The rates and the exemptions are data (see {@link PpwrRecycledContentTable}) and the
 * check itself is made by {@link PpwrRecycledContentCalculator}: this plugin only reads the
 * repository and publishes the outcome.</p>
 *
 * <p>The score is the number of elements failing the rule, and its class is
 * {@value #CLASS_COMPLIANT} when there is none, {@value #CLASS_FAILING} otherwise. The
 * breakdown states one part per outcome, counting its elements, and one step per element, so
 * the failing element is named. Each failing element also raises a requirement on the
 * product: forbidden when its recycled content is below the minimum, tolerated when it is not
 * stated.</p>
 *
 * @author matthieu
 */
@Service("ppwrRecycledContent")
public class PpwrRecycledContent implements ScoreCalculatingPlugin {

	/** Constant <code>SCORE_CODE="PPWRRECYCLED"</code> */
	public static final String SCORE_CODE = "PPWRRECYCLED";

	/** The parts and steps are named after the outcome of the check */
	public static final String PART_PREFIX = "PPWRRECYCLED_";

	/** Class of a product, or of an element, meeting the rule */
	public static final String CLASS_COMPLIANT = "OK";

	/** Class of a product, or of an element, failing the rule */
	public static final String CLASS_FAILING = "KO";

	/** Message of an element holding less recycled plastic than the minimum */
	public static final String MESSAGE_BELOW_MINIMUM = "message.formulate.ppwr.recycledContent.belowMinimum";

	/** Message of an element stating no recycled content */
	public static final String MESSAGE_NOT_STATED = "message.formulate.ppwr.recycledContent.notStated";

	private static final String PERCENT = "%";

	private static final String LABEL_SEPARATOR = " - ";

	private static final String NO_NAME = "";

	private final ScoreDefinitionService scoreDefinitionService;

	private final ScoreResultWriter scoreResultWriter;

	private final NodeService nodeService;

	private final PackagingElementCollector packagingElementCollector;

	/**
	 * <p>Constructor for PpwrRecycledContent.</p>
	 *
	 * @param scoreDefinitionService a {@link fr.becpg.repo.score.ScoreDefinitionService} object
	 * @param scoreResultWriter a {@link fr.becpg.repo.score.ScoreResultWriter} object
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 * @param packagingElementCollector lists the packaging elements of a product
	 */
	@Autowired
	public PpwrRecycledContent(ScoreDefinitionService scoreDefinitionService, ScoreResultWriter scoreResultWriter,
			@Qualifier("nodeService") NodeService nodeService, PackagingElementCollector packagingElementCollector) {
		this.scoreDefinitionService = scoreDefinitionService;
		this.scoreResultWriter = scoreResultWriter;
		this.nodeService = nodeService;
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
		if (definition.isEmpty()) {
			return true;
		}

		List<Verdict> verdicts = verdictsOf(product, definition.get());
		if (!verdicts.isEmpty()) {
			scoreResultWriter.write(scoredEntity, buildContext(verdicts, definition.get()));
			addRequirements(product, verdicts);
		}

		return true;
	}

	/**
	 * {@inheritDoc}
	 *
	 * The score is published by the plugin itself, once its rates are read.
	 */
	@Override
	public Optional<ScoreContext> getScoreContext(ScorableEntity scorableEntity) {
		return Optional.empty();
	}

	private List<Verdict> verdictsOf(ProductData product, ScoreDefinitionItem definition) {
		List<PackagingElement> elements = packagingElementCollector.elementsOf(product);
		if (elements.isEmpty()) {
			return List.of();
		}
		PpwrRecycledContentCalculator calculator = new PpwrRecycledContentCalculator(PpwrRecycledContentTable.of(definition), this::materialCode);
		return calculator.verdictsOf(elements, usageCodesOf(product));
	}

	private ScoreContext buildContext(List<Verdict> verdicts, ScoreDefinitionItem definition) {
		ScoreContext context = newContext(definition);
		Map<Status, Integer> counts = countByStatus(verdicts);

		for (Map.Entry<Status, Integer> count : counts.entrySet()) {
			context.getParts().add(new ScorePart(partCode(count.getKey())).withValue(count.getValue().doubleValue(), null)
					.withScoreClass(classOf(count.getKey())));
		}
		for (Verdict verdict : verdicts) {
			context.getSteps().add(toStep(verdict));
		}

		int failing = counts.getOrDefault(Status.BELOW_MINIMUM, 0) + counts.getOrDefault(Status.NOT_STATED, 0);
		context.setValue((double) failing);
		context.setScoreClass(failing == 0 ? CLASS_COMPLIANT : CLASS_FAILING);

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

	/**
	 * Line of the breakdown stating the verdict on one element: its recycled content, against
	 * the minimum rate it must hold.
	 */
	private ScorePart toStep(Verdict verdict) {
		Double recycled = verdict.element().recycledPercentage();
		return new ScorePart(partCode(verdict.status())).withLabel(labelOf(verdict.element()))
				.withValue(recycled, recycled != null ? PERCENT : null).withCoefficients(null, verdict.requiredRate())
				.withScoreClass(classOf(verdict.status()));
	}

	private String partCode(Status status) {
		return PART_PREFIX + status.name();
	}

	/**
	 * An exempt element neither meets nor fails the rule: it carries no class.
	 */
	private String classOf(Status status) {
		if (status.isFailing()) {
			return CLASS_FAILING;
		}
		return status == Status.COMPLIANT ? CLASS_COMPLIANT : null;
	}

	private void addRequirements(ProductData product, List<Verdict> verdicts) {
		if (product.getReqCtrlList() == null) {
			product.setReqCtrlList(new ArrayList<>());
		}
		for (Verdict verdict : verdicts) {
			requirementOf(verdict).ifPresent(product.getReqCtrlList()::add);
		}
	}

	private Optional<RequirementListDataItem> requirementOf(Verdict verdict) {
		PackagingElement element = verdict.element();
		String elementName = elementName(element);
		String materialName = Optional.ofNullable(materialName(element.material())).orElse(NO_NAME);

		Optional<RequirementListDataItem> requirement = switch (verdict.status()) {
		case BELOW_MINIMUM -> Optional.of(RequirementListDataItem.forbidden().withMessage(
				message(MESSAGE_BELOW_MINIMUM, elementName, materialName, element.recycledPercentage(), verdict.requiredRate())));
		case NOT_STATED -> Optional
				.of(RequirementListDataItem.tolerated().withMessage(message(MESSAGE_NOT_STATED, elementName, materialName, verdict.requiredRate())));
		default -> Optional.empty();
		};

		requirement.ifPresent(item -> item.ofDataType(RequirementDataType.Packaging).addSource(element.source()));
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
	 * Codes of the regulatory usages of a product, read from the repository.
	 */
	private List<String> usageCodesOf(ProductData product) {
		List<String> codes = new ArrayList<>();
		if (product.getRegulatoryUsagesRef() != null) {
			for (NodeRef usage : product.getRegulatoryUsagesRef()) {
				String code = (String) nodeService.getProperty(usage, PLMModel.PROP_REGULATORY_CODE);
				if ((code != null) && !code.isBlank()) {
					codes.add(code.trim());
				}
			}
		}
		return codes;
	}

	/**
	 * Wording of an element in the breakdown: the name it was entered under and its
	 * material, either left out when unknown.
	 */
	private String labelOf(PackagingElement element) {
		List<String> halves = new ArrayList<>();
		Optional.ofNullable(element.label()).filter(label -> !label.isBlank()).ifPresent(halves::add);
		Optional.ofNullable(materialName(element.material())).ifPresent(halves::add);
		return halves.isEmpty() ? null : String.join(LABEL_SEPARATOR, halves);
	}

	/**
	 * Name of an element in a requirement: the name it was entered under, or else the name of
	 * the packaging it belongs to.
	 */
	private String elementName(PackagingElement element) {
		if ((element.label() != null) && !element.label().isBlank()) {
			return element.label();
		}
		return Optional.ofNullable(nameOf(element.source())).orElse(NO_NAME);
	}

	/**
	 * Name of a packaging material, read from the repository as {@link PpwrRecyclability}
	 * states it.
	 *
	 * @param material a {@link org.alfresco.service.cmr.repository.NodeRef} object, may be null
	 * @return a {@link java.lang.String} object, null when the line names no material
	 */
	protected String materialName(NodeRef material) {
		if (material == null) {
			return null;
		}
		Serializable name = nodeService.getProperty(material, BeCPGModel.PROP_LV_VALUE);
		if ((name == null) || name.toString().isBlank()) {
			return nameOf(material);
		}
		return name.toString();
	}

	/**
	 * Code identifying a packaging material in the rates of the score, read from the
	 * repository.
	 *
	 * @param material a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.lang.String} object, null when the material carries no code
	 */
	protected String materialCode(NodeRef material) {
		String code = (String) nodeService.getProperty(material, BeCPGModel.PROP_LV_CODE);
		return ((code == null) || code.isBlank()) ? null : code.trim();
	}

	private String nameOf(NodeRef node) {
		if (node == null) {
			return null;
		}
		Serializable name = nodeService.getProperty(node, ContentModel.PROP_NAME);
		return name != null ? name.toString() : null;
	}
}
