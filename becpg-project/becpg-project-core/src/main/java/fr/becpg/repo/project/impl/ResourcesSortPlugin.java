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
package fr.becpg.repo.project.impl;

import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.entity.datalist.DataListSortPlugin;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;

/**
 * Sorts the tasks by the name of their first resource, then by start date. The sort key of each
 * task is read once before sorting, and the name of each resource once for all its tasks.
 */
@Service
public class ResourcesSortPlugin implements DataListSortPlugin {

	private static final String PLUGIN_ID = "TaskResources";
	private static final Log logger = LogFactory.getLog(ResourcesSortPlugin.class);
	private static final Comparator<String> NAMES = Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER);
	private static final Comparator<Date> DATES = Comparator.nullsLast(Comparator.naturalOrder());

	@Autowired
	private AttributeExtractorService attributeExtractorService;

	@Autowired
	private AssociationService associationService;

	@Autowired
	private NodeService nodeService;

	/**
	 * What a task is sorted on.
	 *
	 * @param resource the name of its first resource, null without resource
	 * @param start its start date
	 */
	private record SortKey(String resource, Date start) {
	}

	/** {@inheritDoc} */
	@Override
	public String getPluginId() {
		return PLUGIN_ID;
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> sort(List<NodeRef> taskList, Map<String, Boolean> sortMap) {
		StopWatch watch = new StopWatch();
		watch.start();

		Map<NodeRef, SortKey> keys = readKeys(taskList);
		taskList.sort((n1, n2) -> compareKeys(keys.get(n1), keys.get(n2)));

		watch.stop();
		if (logger.isDebugEnabled()) {
			logger.debug("Task List sorted in " + watch.getTotalTimeSeconds() + " seconds - size results " + taskList.size());
		}
		return taskList;
	}

	private Map<NodeRef, SortKey> readKeys(List<NodeRef> taskList) {
		Map<NodeRef, String> resourceNames = new HashMap<>();
		Map<NodeRef, SortKey> keys = HashMap.newHashMap(taskList.size());
		for (NodeRef taskNodeRef : taskList) {
			keys.computeIfAbsent(taskNodeRef, task -> new SortKey(resourceName(task, resourceNames),
					(Date) nodeService.getProperty(task, ProjectModel.PROP_TL_START)));
		}
		return keys;
	}

	private String resourceName(NodeRef taskNodeRef, Map<NodeRef, String> resourceNames) {
		NodeRef resourceNodeRef = associationService.getTargetAssoc(taskNodeRef, ProjectModel.ASSOC_TL_RESOURCES);
		if (resourceNodeRef == null) {
			return null;
		}
		if (!resourceNames.containsKey(resourceNodeRef)) {
			resourceNames.put(resourceNodeRef, attributeExtractorService.extractPropName(resourceNodeRef));
		}
		return resourceNames.get(resourceNodeRef);
	}

	private int compareKeys(SortKey k1, SortKey k2) {
		int comp = NAMES.compare(k1.resource(), k2.resource());
		return comp == EQUAL ? DATES.compare(k1.start(), k2.start()) : comp;
	}
}
