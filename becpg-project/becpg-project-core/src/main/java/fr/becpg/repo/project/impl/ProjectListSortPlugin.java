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

import java.io.Serializable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.entity.datalist.DataListSortPlugin;
import fr.becpg.repo.hierarchy.HierarchyHelper;

/**
 * Sorts the projects by hierarchy, then by the requested property. The sort key of each project is
 * read once before sorting: reading the repository from the comparator costs several reads per
 * comparison, which dominates the response time of a list of a thousand projects.
 */
@Service
public class ProjectListSortPlugin implements DataListSortPlugin {

	private static final String PLUGIN_ID = "ProjectList";
	private static final String DEFAULT_SORT = "@bcpg:sort";
	private static final String SORT_PREFIX = "@";
	private static final Log logger = LogFactory.getLog(ProjectListSortPlugin.class);
	private static final Comparator<String> NAMES = Comparator.nullsLast(Comparator.naturalOrder());
	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static final Comparator<Comparable> VALUES = Comparator.nullsLast(Comparator.naturalOrder());

	@Autowired
	private NodeService nodeService;

	/**
	 * What a project is sorted on. The value is compared with values of the same property only.
	 *
	 * @param hierarchy1 the name of its first hierarchy level
	 * @param hierarchy2 the name of its second hierarchy level
	 * @param value the value of the sorted property
	 */
	@SuppressWarnings("rawtypes")
	private record SortKey(String hierarchy1, String hierarchy2, Comparable value) {
	}

	/** {@inheritDoc} */
	@Override
	public String getPluginId() {
		return PLUGIN_ID;
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> sort(List<NodeRef> projectList, Map<String, Boolean> sortMap) {
		StopWatch watch = new StopWatch();
		watch.start();

		boolean ascending = false;
		QName sortProp = ContentModel.PROP_CREATED;
		if (!sortMap.isEmpty()) {
			Map.Entry<String, Boolean> sort = sortMap.entrySet().iterator().next();
			if (!DEFAULT_SORT.equals(sort.getKey())) {
				ascending = sort.getValue();
				sortProp = QName.createQName(sort.getKey().replaceFirst(SORT_PREFIX, ""));
			}
		}

		Map<NodeRef, SortKey> keys = readKeys(projectList, sortProp);
		final boolean sortAscending = ascending;
		projectList.sort((n1, n2) -> compareKeys(keys.get(n1), keys.get(n2), sortAscending));

		watch.stop();
		if (logger.isDebugEnabled()) {
			logger.debug("Project List sorted in " + watch.getTotalTimeSeconds() + " seconds - size results " + projectList.size());
		}
		return projectList;
	}

	private Map<NodeRef, SortKey> readKeys(List<NodeRef> projectList, QName sortProp) {
		Map<NodeRef, String> hierarchyNames = new HashMap<>();
		Map<NodeRef, SortKey> keys = HashMap.newHashMap(projectList.size());
		for (NodeRef projectNodeRef : projectList) {
			keys.computeIfAbsent(projectNodeRef,
					project -> new SortKey(hierarchyName(nodeService.getProperty(project, ProjectModel.PROP_PROJECT_HIERARCHY1), hierarchyNames),
							hierarchyName(nodeService.getProperty(project, ProjectModel.PROP_PROJECT_HIERARCHY2), hierarchyNames),
							toComparable(nodeService.getProperty(project, sortProp))));
		}
		return keys;
	}

	private String hierarchyName(Serializable hierarchy, Map<NodeRef, String> hierarchyNames) {
		if (!(hierarchy instanceof NodeRef hierarchyNodeRef)) {
			return null;
		}
		if (!hierarchyNames.containsKey(hierarchyNodeRef)) {
			hierarchyNames.put(hierarchyNodeRef, HierarchyHelper.getHierachyName(hierarchyNodeRef, nodeService));
		}
		return hierarchyNames.get(hierarchyNodeRef);
	}

	@SuppressWarnings("rawtypes")
	private Comparable toComparable(Serializable property) {
		if (property == null) {
			return null;
		}
		return property instanceof Comparable comparable ? comparable : property.toString();
	}

	private int compareKeys(SortKey k1, SortKey k2, boolean ascending) {
		int comp = NAMES.compare(k1.hierarchy1(), k2.hierarchy1());
		if (EQUAL == comp) {
			comp = NAMES.compare(k1.hierarchy2(), k2.hierarchy2());
		}
		if (EQUAL == comp) {
			comp = ascending ? VALUES.compare(k1.value(), k2.value()) : VALUES.compare(k2.value(), k1.value());
		}
		return comp;
	}
}
