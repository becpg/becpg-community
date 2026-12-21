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
package fr.becpg.repo.search.embedding;

import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.tenant.TenantService;
import org.alfresco.repo.tenant.TenantUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import fr.becpg.model.PublicationModel;
import fr.becpg.repo.publication.PublicationChannelService;

/**
 * Reads the aspects vectorised on the instance from the configuration of the AI publication channel
 * ({@code becpg.search.embedding.channel-id}, {@code becpg-ai} by default: the channel becpg-ai already reads), key
 * {@code embedding}. Without channel, key or a readable configuration, the {@code food} pack applies. The packs are the
 * {@code alfresco/module/becpg-plm-core/embedding/<pack>.json} resources. The configuration is read again when the
 * channel changes.
 */
@Service("embeddingAspectConfigService")
public class EmbeddingAspectConfigService {

	private static final Log logger = LogFactory.getLog(EmbeddingAspectConfigService.class);

	private static final String PACK_LOCATION = "alfresco/module/becpg-plm-core/embedding/%s.json";
	private static final String EMBEDDING_KEY = "embedding";

	private final PublicationChannelService publicationChannelService;
	private final NodeService nodeService;
	private final String channelId;
	private final Map<String, Cached> cacheByTenant = new ConcurrentHashMap<>();

	/**
	 * @param publicationChannelService finds the AI channel
	 * @param nodeService reads its configuration
	 * @param channelId the AI channel id
	 */
	public EmbeddingAspectConfigService(PublicationChannelService publicationChannelService, @Qualifier("nodeService") NodeService nodeService,
			@Value("${becpg.search.embedding.channel-id:becpg-ai}") String channelId) {
		this.publicationChannelService = publicationChannelService;
		this.nodeService = nodeService;
		this.channelId = channelId;
	}

	/**
	 * Run as a user who can read the channel (the system user for the indexer).
	 *
	 * @return the aspects of the instance
	 */
	public EmbeddingAspectConfig getConfig() {
		String tenant = currentTenant();
		NodeRef channel = publicationChannelService.getChannelById(channelId);
		Date modified = channel == null ? null : (Date) nodeService.getProperty(channel, ContentModel.PROP_MODIFIED);
		Cached cached = cacheByTenant.get(tenant);
		if (cached != null && sameDate(cached.modified(), modified) && cached.found() == (channel != null)) {
			return cached.config();
		}
		EmbeddingAspectConfig config = read(channel);
		cacheByTenant.put(tenant, new Cached(channel != null, modified, config));
		return config;
	}

	private static String currentTenant() {
		String domain = TenantUtil.getCurrentDomain();
		return (domain == null) || domain.isEmpty() ? TenantService.DEFAULT_DOMAIN : domain;
	}

	private EmbeddingAspectConfig read(NodeRef channel) {
		JSONObject embedding = null;
		if (channel != null) {
			Serializable raw = nodeService.getProperty(channel, PublicationModel.PROP_PUBCHANNEL_CONFIG);
			if (raw != null && !raw.toString().isBlank()) {
				try {
					embedding = new JSONObject(raw.toString()).optJSONObject(EMBEDDING_KEY);
				} catch (JSONException e) {
					logger.warn("The configuration of channel " + channelId + " is not JSON, default embedding aspects used: " + e.getMessage());
				}
			}
		}
		try {
			return EmbeddingAspectConfig.of(embedding, EmbeddingAspectConfigService::readPack, Locale.getDefault());
		} catch (RuntimeException e) {
			logger.warn("Invalid embedding configuration of channel " + channelId + ", default aspects used: " + e.getMessage());
			return EmbeddingAspectConfig.of(null, EmbeddingAspectConfigService::readPack, Locale.getDefault());
		}
	}

	/**
	 * @param name the pack name
	 * @return the pack, {@code null} when there is no such resource
	 */
	static JSONObject readPack(String name) {
		if (!name.matches("[a-z0-9-]+")) {
			return null;
		}
		try (InputStream input = EmbeddingAspectConfigService.class.getClassLoader().getResourceAsStream(String.format(PACK_LOCATION, name))) {
			return input == null ? null : new JSONObject(new String(input.readAllBytes(), StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new IllegalStateException("Cannot read the embedding aspect pack " + name, e);
		}
	}

	private static boolean sameDate(Date a, Date b) {
		return a == null ? b == null : a.equals(b);
	}

	private record Cached(boolean found, Date modified, EmbeddingAspectConfig config) {
	}
}
