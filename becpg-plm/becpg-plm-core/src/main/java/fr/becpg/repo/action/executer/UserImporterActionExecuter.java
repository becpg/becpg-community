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
package fr.becpg.repo.action.executer;

import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;

import org.alfresco.repo.action.executer.ActionExecuterAbstractBase;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.transaction.AlfrescoTransactionSupport;
import org.alfresco.repo.transaction.RetryingTransactionHelper;
import org.alfresco.service.cmr.action.Action;
import org.alfresco.service.cmr.action.ParameterDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.transaction.TransactionService;
import org.alfresco.util.transaction.TransactionListenerAdapter;
import org.alfresco.util.transaction.TransactionSupportUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.repo.importer.ImportService;
import fr.becpg.repo.importer.ImporterException;
import fr.becpg.repo.importer.user.UserImporterService;

/**
 * <p>UserImporterActionExecuter class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class UserImporterActionExecuter extends ActionExecuterAbstractBase {
	
	/** Constant <code>_logger</code> */
	private static final Log _logger = LogFactory.getLog(UserImporterActionExecuter.class);

	/** Constant <code>NAME="import-user"</code> */
	public static final String NAME = "import-user";
	/** Constant <code>PARAM_VALUE_EXTENSION=".csv"</code> */
	public static final String PARAM_CSV_EXTENSION = ".csv";
	/** Constant <code>PARAM_XLSX_EXTENSION=".xlsx"</code> */
	public static final String PARAM_XLSX_EXTENSION = ".xlsx";
	
	/** Constant <code>LOG_STARTING_DATE="Starting date: "</code> */
	private static final String LOG_STARTING_DATE = "Starting date: ";	
	/** Constant <code>LOG_ENDING_DATE="Ending date: "</code> */
	private static final String LOG_ENDING_DATE = "Ending date: ";	
	/** Constant <code>LOG_ERROR="Error: "</code> */
	private static final String LOG_ERROR = "Error: ";	
	/** Constant <code>LOG_SEPARATOR="\n"</code> */
	private static final String LOG_SEPARATOR = "\n";

	private static final String KEY_FILES_TO_IMPORT = UserImporterActionExecuter.class.getName() + ".filesToImport";

	private UserImporterService userImporterService;
	
	private ImportService importService;

	private TransactionService transactionService;

	private NodeService nodeService;

	private ThreadPoolExecutor importThreadExecuter;

	private final TransactionListenerAdapter transactionListener = new UserImportTransactionListener();

	/**
	 * Sets the import service.
	 *
	 * @param importService the new import service
	 */
	public void setImportService(ImportService importService) {
		this.importService = importService;
	}	

	/**
	 * <p>Setter for the field <code>userImporterService</code>.</p>
	 *
	 * @param userImporterService a {@link fr.becpg.repo.importer.user.UserImporterService} object.
	 */
	public void setUserImporterService(UserImporterService userImporterService) {
		this.userImporterService = userImporterService;
	}

	/**
	 * <p>Setter for the field <code>transactionService</code>.</p>
	 *
	 * @param transactionService a {@link org.alfresco.service.transaction.TransactionService} object
	 */
	public void setTransactionService(TransactionService transactionService) {
		this.transactionService = transactionService;
	}

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>Setter for the field <code>importThreadExecuter</code>.</p>
	 *
	 * @param importThreadExecuter the pool that runs the imports once the upload is committed
	 */
	public void setImportThreadExecuter(ThreadPoolExecutor importThreadExecuter) {
		this.importThreadExecuter = importThreadExecuter;
	}

	/**
	 * Registers the uploaded file for an import run after the upload is committed. Run inside the
	 * upload transaction, as a synchronous rule does, the import locked rows that this transaction
	 * still held and blocked every write on them; each retry of the upload also replayed the whole
	 * file and sent the account mails again.
	 */
	@Override
	protected void executeImpl(Action action, NodeRef actionedUponNodeRef) {
		AlfrescoTransactionSupport.bindListener(transactionListener);
		Set<NodeRef> nodeRefs = TransactionSupportUtil.getResource(KEY_FILES_TO_IMPORT);
		if (nodeRefs == null) {
			nodeRefs = new HashSet<>();
			TransactionSupportUtil.bindResource(KEY_FILES_TO_IMPORT, nodeRefs);
		}
		nodeRefs.add(actionedUponNodeRef);
	}

	/**
	 * Imports the users of a file in a transaction of its own, then moves the file to the done or
	 * failed folder. Each row commits in its own transaction, which sends the mail of its account:
	 * the import is therefore never replayed, a replay would reset the passwords of the rows already
	 * committed and mail them again. An import that fails anyway sends its file to the failed folder.
	 *
	 * @param fileNodeRef the uploaded file
	 */
	void importFile(NodeRef fileNodeRef) {
		RetryingTransactionHelper txHelper = transactionService.getRetryingTransactionHelper();
		txHelper.setMaxRetries(0);
		try {
			txHelper.doInTransaction(() -> {
				importFileIfPresent(fileNodeRef);
				return null;
			}, false, true);
		} catch (RuntimeException e) {
			_logger.error("Cannot import users of " + fileNodeRef, e);
			importService.moveImportedFile(fileNodeRef, true, LOG_ERROR + e.getMessage(), null);
		}
	}

	private void importFileIfPresent(NodeRef fileNodeRef) {
		if (nodeService.exists(fileNodeRef)) {
			importUsersThenMoveFile(fileNodeRef);
		} else {
			_logger.warn("User import file removed before its import: " + fileNodeRef);
		}
	}

	private void importUsersThenMoveFile(NodeRef actionedUponNodeRef) {
		StringBuilder logBuilder = new StringBuilder(LOG_STARTING_DATE);
		logBuilder.append(Calendar.getInstance().getTime());
		
		AtomicBoolean hasFailed = new AtomicBoolean(Boolean.FALSE);
		
		if (_logger.isDebugEnabled()) {
			_logger.debug("Executing importusercsv action");
		}
		
		try {
			userImporterService.importUser(actionedUponNodeRef);
		} catch (ImporterException e) {
			hasFailed.set(Boolean.TRUE);
			_logger.error("Cannot import users",e);
		
			logBuilder.append(LOG_SEPARATOR);
			logBuilder.append(LOG_ERROR).append(e.getMessage());
		} 
		finally{
			logBuilder.append(LOG_SEPARATOR);
			logBuilder.append(LOG_ENDING_DATE).append(Calendar.getInstance().getTime());
		}
		
		AlfrescoTransactionSupport.bindListener(new TransactionListenerAdapter() {
			@Override
			public void afterCommit() {
				_logger.debug("move file in folder. HasFailed: " + hasFailed.get());
				importService.moveImportedFile(actionedUponNodeRef, hasFailed.get(), logBuilder.toString(), null);
			}
		});
	}

	/** {@inheritDoc} */
	@Override
	protected void addParameterDefinitions(List<ParameterDefinition> paramList) {

	}

	/**
	 * Queues the import of the files uploaded by the transaction, once it is committed, as the user
	 * who uploaded them.
	 */
	private class UserImportTransactionListener extends TransactionListenerAdapter {

		@Override
		public void afterCommit() {
			Set<NodeRef> nodeRefs = TransactionSupportUtil.getResource(KEY_FILES_TO_IMPORT);
			if (nodeRefs != null) {
				String uploader = AuthenticationUtil.getFullyAuthenticatedUser();
				for (NodeRef nodeRef : nodeRefs) {
					importThreadExecuter.execute(() -> AuthenticationUtil.runAs(() -> {
						importFile(nodeRef);
						return null;
					}, uploader));
				}
			}
		}
	}
}
