/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.customs;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Finds the claims a regulation puts on a product through its customs codes: the claims whose
 * {@code bcpg:labelClaimCustomsCodes} holds at least one code prefix.
 *
 * <p>The prefixes are read once and cached; {@link RegulatedClaimPolicy} clears the cache when a claim
 * changes.</p>
 *
 * @author matthieu
 */
@Service("regulatedClaimService")
public class RegulatedClaimService {

	private static final Log logger = LogFactory.getLog(RegulatedClaimService.class);

	private static final String CACHE_KEY = RegulatedClaimService.class.getName();

	private static final String PREFIXES_CACHE_ENTRY = "prefixesByClaim";

	private final BeCPGCacheService beCPGCacheService;

	private final NodeService nodeService;

	/**
	 * Creates the service.
	 *
	 * @param beCPGCacheService caches the prefixes of the claims
	 * @param nodeService reads the claims
	 */
	@Autowired
	public RegulatedClaimService(BeCPGCacheService beCPGCacheService, @Qualifier("nodeService") NodeService nodeService) {
		this.beCPGCacheService = beCPGCacheService;
		this.nodeService = nodeService;
	}

	/**
	 * Lists the claims whose code prefixes cover one of the customs codes.
	 *
	 * @param customsCodes the customs codes of a product
	 * @return the matching claims, empty when no code is given
	 */
	public List<NodeRef> claimsMatching(Collection<String> customsCodes) {
		List<NodeRef> claims = new ArrayList<>();
		if ((customsCodes == null) || customsCodes.isEmpty()) {
			return claims;
		}
		for (Map.Entry<NodeRef, List<String>> entry : prefixesByClaim().entrySet()) {
			if (new CustomsCodeMatcher(entry.getValue()).matchesAny(customsCodes)) {
				claims.add(entry.getKey());
			}
		}
		return claims;
	}

	/**
	 * Clears the cached prefixes, to be called when a claim is created, changed or deleted.
	 */
	public void clearCache() {
		beCPGCacheService.clearCache(CACHE_KEY);
	}

	private Map<NodeRef, List<String>> prefixesByClaim() {
		// Read as system: the cache is shared by every user, whatever the read groups of the claims
		return beCPGCacheService.getFromCache(CACHE_KEY, PREFIXES_CACHE_ENTRY, () -> AuthenticationUtil.runAsSystem(this::readPrefixesByClaim));
	}

	private HashMap<NodeRef, List<String>> readPrefixesByClaim() {
		HashMap<NodeRef, List<String>> prefixesByClaim = new HashMap<>();
		List<NodeRef> claims = BeCPGQueryBuilder.createQuery().inDB().ofType(PLMModel.TYPE_LABEL_CLAIM).maxResults(RepoConsts.MAX_RESULTS_UNLIMITED)
				.list();
		for (NodeRef claim : claims) {
			List<String> prefixes = prefixesOf(claim);
			if (!prefixes.isEmpty() && !isDeleted(claim)) {
				prefixesByClaim.put(claim, prefixes);
			}
		}
		if (logger.isDebugEnabled()) {
			logger.debug("Found " + prefixesByClaim.size() + " claims triggered by customs codes");
		}
		return prefixesByClaim;
	}

	private List<String> prefixesOf(NodeRef claim) {
		Serializable value = nodeService.getProperty(claim, PLMModel.PROP_LABEL_CLAIM_CUSTOMS_CODES);
		List<String> prefixes = new ArrayList<>();
		if (value instanceof Collection<?> values) {
			for (Object prefix : values) {
				if ((prefix != null) && !prefix.toString().isBlank()) {
					prefixes.add(prefix.toString().trim());
				}
			}
		}
		return prefixes;
	}

	private boolean isDeleted(NodeRef claim) {
		return Boolean.TRUE.equals(nodeService.getProperty(claim, BeCPGModel.PROP_IS_DELETED));
	}
}
