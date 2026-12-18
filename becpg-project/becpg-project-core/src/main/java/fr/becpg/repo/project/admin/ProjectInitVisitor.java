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
package fr.becpg.repo.project.admin;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AuthorityType;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.cmr.site.SiteInfo;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.ProjectGroup;
import fr.becpg.model.ProjectModel;
import fr.becpg.repo.ProjectRepoConsts;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.admin.impl.AbstractInitVisitorImpl;
import fr.becpg.repo.entity.EntitySystemService;
import fr.becpg.repo.entity.EntityTplService;
import fr.becpg.repo.helper.ContentHelper;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.report.template.ReportTplInformation;
import fr.becpg.repo.report.template.ReportTplService;
import fr.becpg.repo.report.template.ReportType;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.report.client.ReportFormat;

/**
 * <p>ProjectInitVisitor class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service
public class ProjectInitVisitor extends AbstractInitVisitorImpl {

	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_PROJECTS="ExportProjects"</code> */
	private static final String PATH_REPORTS_EXPORT_SEARCH_PROJECTS = "ExportProjects";

	/** Constant <code>EXPORT_PROJECTS_REPORT_RPTFILE_PATH="beCPG/birt/project/ProjectsReport.rptde"{trunked}</code> */
	private static final String EXPORT_PROJECTS_REPORT_RPTFILE_PATH = "beCPG/birt/project/ProjectsReport.rptdesign";

	private static final String PATH_REPORTS_EXPORT_SEARCH_RESOURCES_ALLOCATION = "ExportResourcesAllocation";

	private static final String EXPORT_RESOURCES_ALLOCATION_XLSX_PATH = "beCPG/birt/exportsearch/project/%s/ExportResourcesAllocation.xlsx";

	/** Constant <code>EXPORT_PROJECTS_REPORT_XMLFILE_PATH="beCPG/birt/project/ExportSearchQuery.xm"{trunked}</code> */
	private static final String EXPORT_PROJECTS_REPORT_XMLFILE_PATH = "beCPG/birt/project/ExportSearchQuery.xml";

	/** Constant <code>EMAIL_TEMPLATES="./app:dictionary/app:email_templates"</code> */
	public static final String EMAIL_TEMPLATES = "./app:dictionary/app:email_templates";

	/** Constant <code>PROJECT_REPORT_CSS_RESOURCE="beCPG/birt/project/project-report.css"</code> */
	private static final String PROJECT_REPORT_CSS_RESOURCE = "beCPG/birt/project/project-report.css";

	/** Constant <code>PROJECT_REPORT_EN_RESOURCE="beCPG/birt/project/ProjectReport_en.pro"{trunked}</code> */
	private static final String PROJECT_REPORT_EN_RESOURCE = "beCPG/birt/project/ProjectReport_en.properties";

	/** Constant <code>PROJECT_REPORT_FR_RESOURCE="beCPG/birt/project/ProjectReport_fr.pro"{trunked}</code> */
	private static final String PROJECT_REPORT_FR_RESOURCE = "beCPG/birt/project/ProjectReport_fr.properties";
	
	/** Constant <code>DEFAULT_PJT_TPL_NAME="plm.project.default.tpl.name"</code> */
	private static final String DEFAULT_PJT_TPL_NAME = "plm.project.default.tpl.name";

	@Autowired
	private EntitySystemService entitySystemService;

	@Autowired
	private EntityTplService entityTplService;

	@Autowired
	private ReportTplService reportTplService;

	@Autowired
	private ContentHelper contentHelper;

	@Autowired
	private NamespaceService namespaceService;
	

	/** {@inheritDoc} */
	@Override
	public List<SiteInfo> visitContainer(NodeRef companyHome) {

		logger.info("Run ProjectInitVisitor ...");

		NodeRef systemNodeRef = visitFolder(companyHome, RepoConsts.PATH_SYSTEM);

		// Lists of characteristics for Project
		visitSystemProjectListValuesEntity(systemNodeRef, ProjectRepoConsts.PATH_PROJECT_LISTS);

		// EntityTemplates
		visitEntityTpls(systemNodeRef);

		visitReports(systemNodeRef);

		createSystemGroups(new String[] { ProjectGroup.ProjectRoles.toString(), createRoleGroup(ContentModel.PROP_CREATOR),
				createRoleGroup(ProjectModel.ASSOC_PROJECT_MANAGER) });

		// MailTemplates
		NodeRef emailsProject = visitFolder(BeCPGQueryBuilder.createQuery().selectNodeByPath(companyHome, EMAIL_TEMPLATES),
				ProjectRepoConsts.PATH_EMAILS_PROJECT);
		contentHelper.addFilesResources(emailsProject, "classpath*:beCPG/mails/project/*.ftl");

		return new ArrayList<>();
	}

	/**
	 * Create the entity templates
	 *
	 * @param systemNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private void visitEntityTpls(NodeRef systemNodeRef) {

		NodeRef entityTplsNodeRef = visitFolder(systemNodeRef, RepoConsts.PATH_ENTITY_TEMPLATES); 
		NodeRef projectTplsNodeRef = visitFolder(entityTplsNodeRef, ProjectRepoConsts.PATH_PROJECT_TEMPLATES); 

		createDefaultProjectTpl(entityTplsNodeRef, projectTplsNodeRef);
		
	}

	/**
	 * <p>createDefaultProjectTpl.</p>
	 *
	 * @param entityTplsNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param projectTplsNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private void createDefaultProjectTpl(NodeRef entityTplsNodeRef, NodeRef projectTplsNodeRef) {
		NodeRef projectTplNodeRef = nodeService.getChildByName(projectTplsNodeRef, ContentModel.ASSOC_CONTAINS,
				I18NUtil.getMessage(DEFAULT_PJT_TPL_NAME));
		
		if (projectTplNodeRef == null) {
			projectTplNodeRef = nodeService.getChildByName(entityTplsNodeRef, ContentModel.ASSOC_CONTAINS,
					I18NUtil.getMessage(DEFAULT_PJT_TPL_NAME));
			
			if (projectTplNodeRef!= null) {
				nodeService.moveNode(projectTplNodeRef, projectTplsNodeRef, ContentModel.ASSOC_CONTAINS,
						nodeService.getPrimaryParent(projectTplNodeRef).getQName());
			}
		}

		if (projectTplNodeRef == null) {
			Set<QName> dataLists = new LinkedHashSet<>();
			dataLists.add(ProjectModel.TYPE_TASK_LIST);
			dataLists.add(ProjectModel.TYPE_DELIVERABLE_LIST);
			dataLists.add(ProjectModel.TYPE_SCORE_LIST);
			dataLists.add(BeCPGModel.TYPE_ACTIVITY_LIST);
			dataLists.add(ProjectModel.TYPE_LOG_TIME_LIST);
			dataLists.add(ProjectModel.TYPE_BUDGET_LIST);
			dataLists.add(ProjectModel.TYPE_INVOICE_LIST);
			dataLists.add(ProjectModel.TYPE_EXPENSE_LIST);

			projectTplNodeRef = entityTplService.createEntityTpl(projectTplsNodeRef, ProjectModel.TYPE_PROJECT, 
					I18NUtil.getMessage(DEFAULT_PJT_TPL_NAME), true, true, dataLists, null);

			entityTplService.createView(projectTplNodeRef, BeCPGModel.TYPE_ENTITYLIST_ITEM, RepoConsts.VIEW_PROPERTIES);
			entityTplService.createView(projectTplNodeRef, BeCPGModel.TYPE_ENTITYLIST_ITEM, RepoConsts.VIEW_DOCUMENTS);
		}
	}

	/**
	 * Create NPD List values
	 *
	 * @param parentNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param path a {@link java.lang.String} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef visitSystemProjectListValuesEntity(NodeRef parentNodeRef, String path) {

		Map<String, QName> entityLists = new LinkedHashMap<>();

		entityLists.put(ProjectRepoConsts.PATH_TASK_LEGENDS, ProjectModel.TYPE_TASK_LEGEND);
		entityLists.put(ProjectRepoConsts.PATH_PROJECT_HIERARCHY, BeCPGModel.TYPE_LINKED_VALUE);
		entityLists.put(ProjectRepoConsts.PATH_REQUEST_STATES, BeCPGModel.TYPE_LIST_VALUE);
		entityLists.put(ProjectRepoConsts.PATH_REQUEST_ORIGINS, BeCPGModel.TYPE_LIST_VALUE);
		entityLists.put(ProjectRepoConsts.PATH_SCORE_CRITERION_TYPES, BeCPGModel.TYPE_LIST_VALUE);
		entityLists.put(ProjectRepoConsts.PATH_SCORE_CRITERIA, ProjectModel.TYPE_SCORE_CRITERION);
		entityLists.put(ProjectRepoConsts.PATH_SPONSORS, BeCPGModel.TYPE_LIST_VALUE);
		entityLists.put(ProjectRepoConsts.PATH_TIME_TYPES, BeCPGModel.TYPE_LIST_VALUE);
		entityLists.put(ProjectRepoConsts.PATH_RESOURCE_COSTS, ProjectModel.TYPE_RESOURCE_COST);
		entityLists.put(ProjectRepoConsts.PATH_CALENDARS, ProjectModel.TYPE_CALENDAR);

		return entitySystemService.createSystemEntity(parentNodeRef, path, entityLists);
	}

	/**
	 * Installs the Excel export of the weekly workload per resource, in the language of the instance.
	 * A template of the same name already in place, possibly customised, is left untouched.
	 *
	 * @param exportSearchProjectNodeRef the folder of the project search exports
	 * @throws IOException if the template cannot be read
	 */
	private void visitResourcesAllocationExport(NodeRef exportSearchProjectNodeRef) throws IOException {
		ReportTplInformation reportTplInformation = new ReportTplInformation();
		reportTplInformation.setReportType(ReportType.ExportSearch);
		reportTplInformation.setReportFormat(ReportFormat.XLSX);
		reportTplInformation.setNodeType(ProjectModel.TYPE_PROJECT);
		reportTplInformation.setDefaultTpl(false);
		reportTplInformation.setSystemTpl(false);

		reportTplService.createTplRptDesign(exportSearchProjectNodeRef,
				TranslateHelper.getTranslatedPath(PATH_REPORTS_EXPORT_SEARCH_RESOURCES_ALLOCATION),
				TranslateHelper.getLocaleAwarePath(EXPORT_RESOURCES_ALLOCATION_XLSX_PATH), reportTplInformation, false);
	}

	/**
	 * <p>visitReports.</p>
	 *
	 * @param systemNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private void visitReports(NodeRef systemNodeRef) {

		// reports folder
		NodeRef reportsNodeRef = visitFolder(systemNodeRef, RepoConsts.PATH_REPORTS);

		/*
		 * Export Search reports
		 */
		NodeRef exportSearchNodeRef = visitFolder(reportsNodeRef, RepoConsts.PATH_REPORTS_EXPORT_SEARCH);

		try {

			NodeRef exportSearchProjectNodeRef = visitFolder(exportSearchNodeRef, PATH_REPORTS_EXPORT_SEARCH_PROJECTS);

			String[] projectReportResources = { PROJECT_REPORT_CSS_RESOURCE, PROJECT_REPORT_FR_RESOURCE, PROJECT_REPORT_EN_RESOURCE };
			List<NodeRef> resources = new ArrayList<>();

			for (String element : projectReportResources) {
				resources.add(reportTplService.createTplRessource(exportSearchProjectNodeRef, element, false));
			}

			ReportTplInformation reportTplInformation = new ReportTplInformation();
			reportTplInformation.setReportType(ReportType.ExportSearch);
			reportTplInformation.setReportFormat(ReportFormat.PDF);
			reportTplInformation.setNodeType(ProjectModel.TYPE_PROJECT);
			reportTplInformation.setDefaultTpl(true);
			reportTplInformation.setSystemTpl(false);
			reportTplInformation.setResources(resources);
			reportTplInformation.setSupportedLocale(Arrays.asList("fr", "en"));

			reportTplService.createTplRptDesign(exportSearchProjectNodeRef, TranslateHelper.getTranslatedPath(PATH_REPORTS_EXPORT_SEARCH_PROJECTS),
					EXPORT_PROJECTS_REPORT_RPTFILE_PATH, reportTplInformation, false);

			reportTplService.createTplRessource(exportSearchProjectNodeRef, EXPORT_PROJECTS_REPORT_XMLFILE_PATH, false);

			visitResourcesAllocationExport(exportSearchProjectNodeRef);

		} catch (IOException e) {
			logger.error("Failed to create export search report tpl.", e);
		}

	}

	/**
	 * <p>createSystemGroups.</p>
	 *
	 * @param groups an array of {@link java.lang.String} objects
	 */
	private void createSystemGroups(String[] groups) {

		createGroups(groups);

		// Group hierarchy
		Set<String> authorities = authorityService.getContainedAuthorities(AuthorityType.GROUP,
				PermissionService.GROUP_PREFIX + ProjectGroup.ProjectRoles.toString(), true);
		if (!authorities.contains(PermissionService.GROUP_PREFIX + createRoleGroup(ContentModel.PROP_CREATOR))) {
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + ProjectGroup.ProjectRoles.toString(),
					PermissionService.GROUP_PREFIX + createRoleGroup(ContentModel.PROP_CREATOR));
		}
		if (!authorities.contains(PermissionService.GROUP_PREFIX + createRoleGroup(ProjectModel.ASSOC_PROJECT_MANAGER))) {
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + ProjectGroup.ProjectRoles.toString(),
					PermissionService.GROUP_PREFIX + createRoleGroup(ProjectModel.ASSOC_PROJECT_MANAGER));
		}
	}

	/**
	 * <p>createRoleGroup.</p>
	 *
	 * @param qName a {@link org.alfresco.service.namespace.QName} object.
	 * @return a {@link java.lang.String} object.
	 */
	protected String createRoleGroup(QName qName) {
		return ProjectRepoConsts.PROJECT_GROUP_PREFIX + qName.toPrefixString(namespaceService).replace(":", "_");
	}

	/** {@inheritDoc} */
	@Override
	public Integer initOrder() {
		return 2;
	}

}
