
package fr.becpg.repo.report.search.actions;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.download.DownloadStatusUpdateService;
import org.alfresco.repo.download.DownloadStorage;
import org.alfresco.repo.transaction.RetryingTransactionHelper;
import org.alfresco.service.cmr.repository.ContentIOException;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import fr.becpg.common.BeCPGException;
import fr.becpg.repo.helper.ExcelStreamHelper;
import fr.becpg.repo.report.search.impl.ExcelReportSearchRenderer;
import fr.becpg.repo.report.search.impl.ExcelReportSearchRenderer.ExcelSheetExportContext;

/**
 * Handler for exporting node content to Excel file
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class ExcelSearchDownloadExporter extends AbstractSearchDownloadExporter {

	/** Constant <code>logger</code> */
	private static Log logger = LogFactory.getLog(ExcelSearchDownloadExporter.class);

	/** Number of rows kept in memory before being flushed to disk */
	private static final int ROW_ACCESS_WINDOW_SIZE = 100;

	private ExcelReportSearchRenderer excelReportSearchRenderer;

	private ContentService contentService;

	private SXSSFWorkbook workbook;

	private List<Sheet> sheets = new ArrayList<>();

	Map<String, ExcelSheetExportContext> context = new HashMap<>();

	private int nodesSinceLastCacheClear = 0;
	private final int cacheClearEvery;
	private String[] parameters;

	/**
	 * <p>Constructor for ExcelSearchDownloadExporter.</p>
	 *
	 * @param transactionHelper a {@link org.alfresco.repo.transaction.RetryingTransactionHelper} object
	 * @param updateService a {@link org.alfresco.repo.download.DownloadStatusUpdateService} object
	 * @param downloadStorage a {@link org.alfresco.repo.download.DownloadStorage} object
	 * @param contentService a {@link org.alfresco.service.cmr.repository.ContentService} object
	 * @param excelReportSearchRenderer a {@link fr.becpg.repo.report.search.impl.ExcelReportSearchRenderer} object
	 * @param downloadNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param templateNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param nbOfLines a {@link java.lang.Long} object
	 */
	public ExcelSearchDownloadExporter(RetryingTransactionHelper transactionHelper, DownloadStatusUpdateService updateService,
			DownloadStorage downloadStorage, ContentService contentService, ExcelReportSearchRenderer excelReportSearchRenderer,
			NodeRef downloadNodeRef, NodeRef templateNodeRef, Long nbOfLines) {
		this(transactionHelper, updateService, downloadStorage, contentService, excelReportSearchRenderer, downloadNodeRef, templateNodeRef, nbOfLines, null);
	}

	/**
	 * <p>Constructor for ExcelSearchDownloadExporter.</p>
	 *
	 * @param transactionHelper a {@link org.alfresco.repo.transaction.RetryingTransactionHelper} object
	 * @param updateService a {@link org.alfresco.repo.download.DownloadStatusUpdateService} object
	 * @param downloadStorage a {@link org.alfresco.repo.download.DownloadStorage} object
	 * @param contentService a {@link org.alfresco.service.cmr.repository.ContentService} object
	 * @param excelReportSearchRenderer a {@link fr.becpg.repo.report.search.impl.ExcelReportSearchRenderer} object
	 * @param downloadNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param templateNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param nbOfLines a {@link java.lang.Long} object
	 * @param parameters an array of {@link java.lang.String} objects.
	 * @since 25.3.0.34
	 */
	public ExcelSearchDownloadExporter(RetryingTransactionHelper transactionHelper, DownloadStatusUpdateService updateService,
			DownloadStorage downloadStorage, ContentService contentService, ExcelReportSearchRenderer excelReportSearchRenderer,
			NodeRef downloadNodeRef, NodeRef templateNodeRef, Long nbOfLines, String[] parameters) {
		super(transactionHelper, updateService, downloadStorage, downloadNodeRef, templateNodeRef, nbOfLines);
		this.contentService = contentService;
		this.excelReportSearchRenderer = excelReportSearchRenderer;
		this.cacheClearEvery = 1000;
		this.parameters = parameters;
	}

	/** {@inheritDoc} */
	@Override
	public void startExport() {
		ContentReader reader = contentService.getReader(templateNodeRef, ContentModel.PROP_CONTENT);

		try {
			XSSFWorkbook template = new XSSFWorkbook(reader.getContentInputStream());

			readTemplateHeaders(template);

			workbook = new SXSSFWorkbook(template, ROW_ACCESS_WINDOW_SIZE);
			workbook.setCompressTempFiles(true);

			for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
				SXSSFSheet sheet = workbook.getSheetAt(i);

				// Columns have to be tracked to stay auto-sizeable once the rows are flushed to disk
				sheet.trackAllColumnsForAutoSizing();

				sheets.add(i, sheet);
			}

		} catch (ContentIOException | IOException e) {
			throw new BeCPGException("Cannot read the excel report template: " + templateNodeRef, e);
		}
	}

	/**
	 * Read the header of each sheet on the template itself: once the workbook is wrapped for
	 * streaming, the rows already written are no longer randomly accessible.
	 *
	 * @param template a {@link org.apache.poi.xssf.usermodel.XSSFWorkbook} object
	 */
	private void readTemplateHeaders(XSSFWorkbook template) {
		QName mainType = null;
		for (int i = 0; i < template.getNumberOfSheets(); i++) {
			XSSFSheet templateSheet = template.getSheetAt(i);

			final QName currentMainType = mainType;
			ExcelSheetExportContext sheetContext = transactionHelper
					.doInTransaction(() -> excelReportSearchRenderer.readHeader(templateSheet, currentMainType, parameters), true, true);

			if (sheetContext != null) {
				if (sheetContext.getMainType() != null) {
					mainType = sheetContext.getMainType();
				}
				clearDataRows(templateSheet, sheetContext.getRownum());
			}

			context.put(templateSheet.getSheetName(), sheetContext);
		}
	}

	/**
	 * Remove any template row at or after {@code firstRowNum} before wrapping the workbook in an
	 * {@link SXSSFWorkbook}: POI treats every row already present in the template sheet as flushed
	 * to disk and rejects {@code createRow(n)} for any {@code n <= sheet.getLastRowNum()}.
	 *
	 * @param sheet a {@link org.apache.poi.xssf.usermodel.XSSFSheet} object
	 * @param firstRowNum the index of the first data row that will be written
	 */
	private void clearDataRows(XSSFSheet sheet, int firstRowNum) {
		if ((sheet.getPhysicalNumberOfRows() == 0) || (sheet.getLastRowNum() < firstRowNum)) {
			return;
		}

		List<Row> rowsToRemove = new ArrayList<>();
		for (Row row : sheet) {
			if (row.getRowNum() >= firstRowNum) {
				rowsToRemove.add(row);
			}
		}

		// Ascending order keeps each removeRow() at the header boundary in both the TreeMap and XML store
		for (Row row : rowsToRemove) {
			sheet.removeRow(row);
		}

		for (int i = sheet.getNumMergedRegions() - 1; i >= 0; i--) {
			if (sheet.getMergedRegion(i).getFirstRow() >= firstRowNum) {
				sheet.removeMergedRegion(i);
			}
		}
	}

	/**
	 * {@inheritDoc}
	 *
	 * The sheets of a template all describe the same entity, so they are filled in a single
	 * transaction: opening one per sheet charges the export the price of a transaction for every
	 * single row it writes.
	 */
	@Override
	public void startNode(NodeRef entityNodeRef) {

		incFilesAddedCount();

		transactionHelper.doInTransaction(() -> {
			fillSheets(entityNodeRef);
			return null;
		}, true, true);

		updateStatus();

		clearCachesEveryBatch();
	}

	/**
	 * Write the rows the given entity adds to each sheet of the template.
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private void fillSheets(NodeRef entityNodeRef) {
		for (Sheet sheet : sheets) {
			ExcelSheetExportContext excelSheetExportContext = context.get(sheet.getSheetName());

			if (excelSheetExportContext == null) {
				continue;
			}

			excelReportSearchRenderer.fillSheet(sheet, List.of(entityNodeRef), excelSheetExportContext);

			sheet.setForceFormulaRecalculation(true);
		}
	}

	/**
	 * Drop what was extracted for the entities of the previous batch, to bound the memory an export
	 * holds whatever the number of results.
	 */
	private void clearCachesEveryBatch() {

		nodesSinceLastCacheClear++;

		if (nodesSinceLastCacheClear < cacheClearEvery) {
			return;
		}

		for (ExcelSheetExportContext sheetContext : context.values()) {
			if (sheetContext != null) {
				sheetContext.clearCache();
			}
		}

		nodesSinceLastCacheClear = 0;

		if (logger.isDebugEnabled()) {
			logger.debug("Cleared Excel sheet caches after processing batch of " + cacheClearEvery + " nodes");
		}
	}

	/**
	 * {@inheritDoc}
	 *
	 * A workbook that could not be written entirely is not published: the client would download a
	 * file it can only open by repairing it, instead of being told that its export failed.
	 */
	@Override
	public void endExport() {
		if ((tempFile == null) || (workbook == null)) {
			return;
		}

		try {
			workbook.setForceFormulaRecalculation(true);
			ExcelStreamHelper.writeWorkbook(workbook, tempFile);
		} catch (ContentIOException | IOException e) {
			throw new BeCPGException("Error generating excel report", e);
		} finally {
			closeWorkbook();
		}
	}

	/**
	 * {@inheritDoc}
	 *
	 * Called by the action on every outcome, so that an export failing halfway still gives its
	 * temporary files back.
	 */
	@Override
	public void releaseResources() {
		closeWorkbook();
	}

	private void closeWorkbook() {
		if (workbook == null) {
			return;
		}

		SXSSFWorkbook toClose = workbook;
		workbook = null;

		try {
			toClose.close();
		} catch (IOException e) {
			logger.error("Cannot close excel workbook", e);
		} finally {
			// Streaming keeps the flushed rows in temporary files that POI only removes on demand
			toClose.dispose();
		}
	}

}
