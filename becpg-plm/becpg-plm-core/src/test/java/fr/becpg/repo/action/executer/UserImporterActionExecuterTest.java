package fr.becpg.repo.action.executer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;
import java.util.concurrent.ThreadPoolExecutor;

import org.alfresco.repo.transaction.AlfrescoTransactionSupport;
import org.alfresco.repo.transaction.RetryingTransactionHelper;
import org.alfresco.repo.transaction.RetryingTransactionHelper.RetryingTransactionCallback;
import org.alfresco.service.cmr.action.Action;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.transaction.TransactionService;
import org.alfresco.util.GUID;
import org.alfresco.util.transaction.TransactionListener;
import org.alfresco.util.transaction.TransactionListenerAdapter;
import org.alfresco.util.transaction.TransactionSupportUtil;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.dao.ConcurrencyFailureException;

import fr.becpg.repo.importer.ImportService;
import fr.becpg.repo.importer.ImporterException;
import fr.becpg.repo.importer.user.UserImporterService;

/**
 * Unit tests of {@link UserImporterActionExecuter}: the rule that imports users must not run the
 * import inside the transaction that uploads the file, but in a transaction of its own once the
 * upload is committed.
 */
public class UserImporterActionExecuterTest {

	private final NodeRef uploadedFileNodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());

	private final UserImporterService userImporterService = mock(UserImporterService.class);

	private final NodeService nodeService = mock(NodeService.class);

	private final ThreadPoolExecutor importThreadExecuter = mock(ThreadPoolExecutor.class);

	private final ImportService importService = mock(ImportService.class);

	private final RetryingTransactionHelper retryingTransactionHelper = mock(RetryingTransactionHelper.class);

	private final UserImporterActionExecuter userImporterActionExecuter = new UserImporterActionExecuter();

	private MockedStatic<AlfrescoTransactionSupport> transactionSupportStatic;

	private MockedStatic<TransactionSupportUtil> transactionSupportUtilStatic;

	@Before
	public void setUp() {
		userImporterActionExecuter.setUserImporterService(userImporterService);
		userImporterActionExecuter.setImportService(importService);
		userImporterActionExecuter.setNodeService(nodeService);
		userImporterActionExecuter.setImportThreadExecuter(importThreadExecuter);
		userImporterActionExecuter.setTransactionService(createTransactionServiceRunningCallbacks());
		transactionSupportStatic = mockStatic(AlfrescoTransactionSupport.class);
		transactionSupportUtilStatic = mockStatic(TransactionSupportUtil.class);
	}

	@After
	public void tearDown() {
		transactionSupportUtilStatic.close();
		transactionSupportStatic.close();
	}

	@Test
	public void shouldNotImportUsersInsideTheUploadTransaction() throws ImporterException {
		userImporterActionExecuter.executeImpl(mock(Action.class), uploadedFileNodeRef);

		verify(userImporterService, never()).importUser(any(NodeRef.class));
		transactionSupportStatic.verify(() -> AlfrescoTransactionSupport.bindListener(any(TransactionListener.class)));
	}

	@Test
	public void shouldQueueOneImportPerUploadedFileOnceTheUploadIsCommitted() {
		userImporterActionExecuter.executeImpl(mock(Action.class), uploadedFileNodeRef);
		transactionSupportUtilStatic.when(() -> TransactionSupportUtil.getResource(any())).thenReturn(Set.of(uploadedFileNodeRef));

		captureUploadTransactionListener().afterCommit();

		verify(importThreadExecuter, times(1)).execute(any(Runnable.class));
	}

	@Test
	public void shouldImportUsersOfAFileStillPresentAfterTheUpload() throws ImporterException {
		when(nodeService.exists(uploadedFileNodeRef)).thenReturn(true);

		userImporterActionExecuter.importFile(uploadedFileNodeRef);

		verify(userImporterService).importUser(uploadedFileNodeRef);
	}

	@Test
	public void shouldSkipAFileRemovedBeforeItsImport() throws ImporterException {
		when(nodeService.exists(uploadedFileNodeRef)).thenReturn(false);

		userImporterActionExecuter.importFile(uploadedFileNodeRef);

		verify(userImporterService, never()).importUser(any(NodeRef.class));
	}

	@Test
	public void shouldNeverReplayAnImportWhoseRowsAreAlreadyCommitted() {
		when(nodeService.exists(uploadedFileNodeRef)).thenReturn(true);

		userImporterActionExecuter.importFile(uploadedFileNodeRef);

		verify(retryingTransactionHelper).setMaxRetries(0);
	}

	@Test
	public void shouldMoveTheFileToTheFailedFolderWhenTheImportTransactionFails() throws ImporterException {
		when(nodeService.exists(uploadedFileNodeRef)).thenReturn(true);
		doThrow(new ConcurrencyFailureException("lock wait timeout")).when(userImporterService).importUser(uploadedFileNodeRef);

		userImporterActionExecuter.importFile(uploadedFileNodeRef);

		verify(importService).moveImportedFile(eq(uploadedFileNodeRef), eq(true), anyString(), isNull());
	}

	private TransactionListenerAdapter captureUploadTransactionListener() {
		ArgumentCaptor<TransactionListenerAdapter> listenerCaptor = ArgumentCaptor.forClass(TransactionListenerAdapter.class);
		transactionSupportStatic.verify(() -> AlfrescoTransactionSupport.bindListener(listenerCaptor.capture()));
		return listenerCaptor.getValue();
	}

	@SuppressWarnings("unchecked")
	private TransactionService createTransactionServiceRunningCallbacks() {
		when(retryingTransactionHelper.doInTransaction(any(RetryingTransactionCallback.class), anyBoolean(), anyBoolean()))
				.thenAnswer(invocation -> ((RetryingTransactionCallback<Object>) invocation.getArgument(0)).execute());
		TransactionService transactionService = mock(TransactionService.class);
		when(transactionService.getRetryingTransactionHelper()).thenReturn(retryingTransactionHelper);
		return transactionService;
	}
}
