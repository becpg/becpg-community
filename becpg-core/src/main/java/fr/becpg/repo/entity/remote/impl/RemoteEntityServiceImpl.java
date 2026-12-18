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
 * You should have received a copy of the GNU Lesser General Public License along with beCPG.
 * If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.entity.remote.impl;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.ParserConfigurationException;

import org.alfresco.model.ContentModel;
import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.ContentWriter;
import org.alfresco.service.cmr.repository.MimetypeService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;
import org.xml.sax.SAXException;

import fr.becpg.common.BeCPGException;
import fr.becpg.repo.entity.remote.RemoteEntityFormat;
import fr.becpg.repo.entity.remote.RemoteEntityService;
import fr.becpg.repo.entity.remote.RemoteParams;
import fr.becpg.repo.entity.remote.RemoteSchemaGenerator;
import fr.becpg.repo.entity.remote.RemoteServiceRegisty;
import fr.becpg.repo.entity.remote.extractor.ExcelXmlEntityVisitor;
import fr.becpg.repo.entity.remote.extractor.ImportEntityJsonVisitor;
import fr.becpg.repo.entity.remote.extractor.ImportEntityXmlVisitor;
import fr.becpg.repo.entity.remote.extractor.JsonEntityVisitor;
import fr.becpg.repo.entity.remote.extractor.JsonSchemaEntityVisitor;
import fr.becpg.repo.entity.remote.extractor.RemoteEntityVisitor;
import fr.becpg.repo.entity.remote.extractor.XmlEntityVisitor;
import fr.becpg.repo.repository.L2CacheSupport;
import fr.becpg.repo.search.impl.AdvSearchIndexCompiler;
import fr.becpg.repo.search.impl.SearchIndexerSettings;

/**
 * <p>RemoteEntityServiceImpl class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("remoteEntityService")
public class RemoteEntityServiceImpl implements RemoteEntityService {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(RemoteEntityServiceImpl.class);

	/** Constant <code>UNKNOW_FORMAT_ERROR="Unknown format %s"</code> */
	private static final String UNKNOW_FORMAT_ERROR = "Unknown format %s";
	/** Constant <code>CREATE_ERROR="Cannot create or update entity: %s at f"{trunked}</code> */
	private static final String CREATE_ERROR = "Cannot create or update entity: %s at format %s - %s";

	@Autowired
	private RemoteServiceRegisty remoteServiceRegisty;
	
	@Autowired
	private NamespaceService namespaceService;

	@Autowired
	private RemoteSchemaGenerator remoteSchemaGenerator;
	

	@Autowired
	private MimetypeService mimetypeService;
	
	@Autowired
	@Qualifier("NodeService")
	private NodeService nodeService;
	

	@Autowired
	@Qualifier("ContentService")
	private ContentService contentService;
	
	@Autowired
	private DictionaryService dictionaryService;

	@Autowired
	private SearchIndexerSettings searchIndexerSettings;

	
	/** {@inheritDoc} */
	@Override
	public RemoteServiceRegisty serviceRegistry() {
		return remoteServiceRegisty;
	}

	/** {@inheritDoc} */
	@Override
	public void getEntity(NodeRef entityNodeRef, OutputStream out, RemoteParams params) {
		RemoteEntityFormat format = params.getFormat();
		RemoteEntityVisitor remoteEntityVisitor = null;
		switch (format) {
		case xml, xml_all, xml_light:
			remoteEntityVisitor = new XmlEntityVisitor(remoteServiceRegisty);
			break;
		case xml_excel:
			remoteEntityVisitor = new ExcelXmlEntityVisitor(remoteServiceRegisty);
			break;
		case json, json_all:
			remoteEntityVisitor = new JsonEntityVisitor(remoteServiceRegisty);
			break;
		case json_schema:
			remoteEntityVisitor = new JsonSchemaEntityVisitor(remoteServiceRegisty);
			break;
		case xsd, xsd_excel:

			remoteSchemaGenerator.generateSchema(out);
			break;
		default:
			throw new BeCPGException(String.format(UNKNOW_FORMAT_ERROR, format.toString()));

		}

		if (remoteEntityVisitor != null) {
			remoteEntityVisitor.setParams(params);

			try {
				remoteEntityVisitor.visit(entityNodeRef, out);
			} catch (Exception e) {
				throw new BeCPGException("Cannot export entity :" + entityNodeRef + " at format: " + format, e);
			}
		}

	}

	/** {@inheritDoc} */
	@Override
	public void getEntitySchema(QName type, OutputStream out, RemoteParams params) {
		RemoteEntityFormat format = params.getFormat();
		switch (format) {
		case xsd, xsd_excel:
			remoteSchemaGenerator.generateSchema(out);
			break;
		case json_schema, json:
			try {
				JsonSchemaEntityVisitor jsonSchemaVisitor = new JsonSchemaEntityVisitor(remoteServiceRegisty);
				jsonSchemaVisitor.setParams(params);

				jsonSchemaVisitor.visit(type, out);
			} catch (Exception e) {
				throw new BeCPGException("Cannot export schema for type :" + type + " at format " + format, e);
			}
			break;
		default:
			throw new BeCPGException(String.format(UNKNOW_FORMAT_ERROR, format.toString()));
		}

	}

	/** {@inheritDoc} */
	@Override
	public NodeRef createOrUpdateEntity(NodeRef entityNodeRef, InputStream in, RemoteParams params) {
		RemoteEntityFormat format = params.getFormat();
		if (RemoteEntityFormat.xml.equals(format) || RemoteEntityFormat.json.equals(format)) {

			final Set<NodeRef> rets = new HashSet<>();

			L2CacheSupport.doInCacheContext(() -> {

				Map<NodeRef, NodeRef> cache = new HashMap<>();

				rets.add(internalCreateOrUpdateEntity(entityNodeRef, null, in, params, cache));

			}, false, false);

			if (rets.isEmpty()) {
				throw new BeCPGException(String.format(CREATE_ERROR, entityNodeRef , format, "No entity created"));
			}

			return rets.iterator().next();

		}

		throw new BeCPGException(String.format(UNKNOW_FORMAT_ERROR, format.toString()));
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef internalCreateOrUpdateEntity(NodeRef entityNodeRef, NodeRef destNodeRef, InputStream in, RemoteParams params, Map<NodeRef, NodeRef> cache) {

		RemoteEntityFormat format = params.getFormat();

		StopWatch watch = null;

		try {

			if (logger.isDebugEnabled()) {
				watch = new StopWatch();
				watch.start();
			}

			try {
				if (RemoteEntityFormat.json.equals(format)) {
					ImportEntityJsonVisitor jsonEntityVisitor = new ImportEntityJsonVisitor(remoteServiceRegisty);

					return jsonEntityVisitor.visit(entityNodeRef, in);
				} else {
					ImportEntityXmlVisitor xmlEntityVisitor = new ImportEntityXmlVisitor(remoteServiceRegisty);

					return xmlEntityVisitor.visit(entityNodeRef, destNodeRef, in);

				}
			} catch (IOException | ParserConfigurationException | SAXException | JSONException e) {
				logger.error("Cannot create or update entity :" + entityNodeRef + " at format " + format, e);
				
				throw new BeCPGException(String.format(CREATE_ERROR, entityNodeRef , format, e.getMessage()),e);
				
			}

		} finally {
			if (logger.isDebugEnabled() && (watch != null)) {
				watch.stop();
				logger.debug("createOrUpdateEntity run in  " + watch.getTotalTimeSeconds() + " seconds ");

			}
		}

	}

	/** {@inheritDoc} */
	@Override
	public void listEntities(PagingResults<NodeRef> entities, OutputStream result, RemoteParams params) throws BeCPGException {

		RemoteEntityFormat format = params.getFormat();
		RemoteEntityVisitor remoteEntityVisitor = null;

		switch (format) {
		case xml:

			remoteEntityVisitor = new XmlEntityVisitor(remoteServiceRegisty);

			break;
		case json:

			remoteEntityVisitor = new JsonEntityVisitor(remoteServiceRegisty);
			break;
		default:
			throw new BeCPGException(String.format(UNKNOW_FORMAT_ERROR, format.toString()));
		}

		remoteEntityVisitor.setParams(params);
		try {
			remoteEntityVisitor.visit(entities, result);
		} catch (Exception e) {
			throw new BeCPGException("Cannot list entities at format " + format, e);
		}

	}

	/** {@inheritDoc} */
	@Override
	public void getEntityData(NodeRef entityNodeRef, OutputStream result, RemoteParams params) {

		RemoteEntityFormat format = params.getFormat();
		RemoteEntityVisitor remoteEntityVisitor = null;

		switch (format) {
		case xml:

			remoteEntityVisitor = new XmlEntityVisitor(remoteServiceRegisty);

			break;
		case json:

			remoteEntityVisitor = new JsonEntityVisitor(remoteServiceRegisty);
			break;
		default:
			throw new BeCPGException(String.format(UNKNOW_FORMAT_ERROR, format.toString()));

		}

		remoteEntityVisitor.setParams(params);
		try {
			remoteEntityVisitor.visitData(entityNodeRef, result);
		} catch (Exception e) {
			throw new BeCPGException("Cannot get entity data at format " + format, e);
		}

	}

	/** {@inheritDoc} */
	@Override
	public void addOrUpdateEntityData(NodeRef entityNodeRef, InputStream in, RemoteParams params) {
		RemoteEntityFormat format = params.getFormat();
		if (RemoteEntityFormat.xml.equals(format)) {
			ImportEntityXmlVisitor xmlEntityVisitor = new ImportEntityXmlVisitor(remoteServiceRegisty);

			String fileName = (String) nodeService.getProperty(entityNodeRef, ContentModel.PROP_NAME);

			String mimetype = mimetypeService.guessMimetype(fileName);
			ContentWriter writer = contentService.getWriter(entityNodeRef, ContentModel.PROP_CONTENT, true);
			writer.setMimetype(mimetype);
			try (OutputStream out = writer.getContentOutputStream()) {
				xmlEntityVisitor.visitData(in, out);
			} catch (IOException | ParserConfigurationException | SAXException e) {
				throw new BeCPGException(String.format(CREATE_ERROR, entityNodeRef , format, e.getMessage()),e);
			}
		} else {
			throw new BeCPGException(String.format(UNKNOW_FORMAT_ERROR, format.toString()));
		}

	}
	
	/** {@inheritDoc} */
	@Override
	public Map<String, String> toSearchCriterion(JSONObject entityJson) {
		Map<String, String> criterionMap  = new HashMap<>();
		if (entityJson.has("cm:name")) {
			criterionMap.put("prop_cm_name", entityJson.getString("cm:name"));
		}
		if (entityJson.has("bcpg:code")) {
			criterionMap.put("prop_bcpg_code", entityJson.getString("bcpg:code"));
		}
		if (entityJson.has("bcpg:erpCode")) {
			criterionMap.put("prop_bcpg_erpCode", entityJson.getString("bcpg:erpCode"));
		}
		if (entityJson.has("attributes")) {
			JSONObject attributes = entityJson.getJSONObject("attributes");
			for (String prop : attributes.keySet()) {
				QName qName = QName.createQName(prop, namespaceService);
				if (dictionaryService.getAssociation(qName) != null) {
					Object value = attributes.get(prop);
					String assocKey = "assoc_" + prop.replace(":", "_") + "_added";
					if (value instanceof JSONObject jsonObject) {
						criterionMap.put(assocKey, "workspace://SpacesStore/" + jsonObject.getString("id"));
					} else if (value instanceof JSONArray jsonArray) {
						List<String> assocValue = new ArrayList<>();
						for (int i = 0; i < jsonArray.length(); i ++) {
							assocValue.add("workspace://SpacesStore/" + jsonArray.getJSONObject(i).getString("id"));
						}
						criterionMap.put(assocKey, String.join(",", assocValue));
					} else {
						criterionMap.put(assocKey, value.toString());
					}
				} else {
					String propValue = attributes.getString(prop);
					String key = "prop_" + prop.replace(":", "_");
					PropertyDefinition propertyDef = dictionaryService.getProperty(qName);
					if (propertyDef != null && propValue.startsWith("[") && propValue.endsWith("]") && propValue.contains(" TO ")) {
						if (propertyDef.getDataType().getName().equals(DataTypeDefinition.DATE)
								|| propertyDef.getDataType().getName().equals(DataTypeDefinition.DATETIME)) {
							key += "-date-range";
						} else {
							key += "-range";
						}
						String[] split = propValue.substring(1, propValue.length() - 1).split(" TO ");
						String lower = split[0].replace("MIN", "").replace("MAX", "");
						String upper = split[1].replace("MIN", "").replace("MAX", "");
						propValue = lower + "|" + upper;
					}
					criterionMap.put(key, propValue);
				}
			}
		}
		if (entityJson.has("datalists") && searchIndexerSettings.isElasticsearchSubsystem()) {
			criterionMap.putAll(toDataListItemCriteria(entityJson.getJSONObject("datalists")));
		} else if (entityJson.has("datalists")) {
			JSONObject datalists = entityJson.getJSONObject("datalists");
			for (String datalistType : datalists.keySet()) {
				JSONArray listItems = datalists.getJSONArray(datalistType);
				for (int i = 0; i < listItems.length(); i++) {
					JSONObject item = listItems.getJSONObject(i);
					criterionMap.putAll(toSearchCriterion(item));
				}
			}
		}
		return criterionMap;
	}

	/**
	 * Turns the data list items of a remote query into one group of criteria per item, so that the index matches all
	 * the attributes of an item on the same line (see {@link AdvSearchIndexCompiler#compileDataListItems(Map)}).
	 *
	 * @param datalists the data list items by list type
	 * @return the criteria, keyed by {@link AdvSearchIndexCompiler#dataListItemKey(int, QName, String, NamespaceService)}
	 */
	private Map<String, String> toDataListItemCriteria(JSONObject datalists) {
		Map<String, String> criterionMap = new HashMap<>();
		int itemIndex = 0;
		for (String datalistType : datalists.keySet()) {
			QName listType = QName.createQName(datalistType, namespaceService);
			JSONArray listItems = datalists.getJSONArray(datalistType);
			for (int i = 0; i < listItems.length(); i++) {
				for (Map.Entry<String, String> attribute : toSearchCriterion(listItems.getJSONObject(i)).entrySet()) {
					criterionMap.put(AdvSearchIndexCompiler.dataListItemKey(itemIndex, listType, attribute.getKey(), namespaceService), attribute.getValue());
				}
				itemIndex++;
			}
		}
		return criterionMap;
	}

}
