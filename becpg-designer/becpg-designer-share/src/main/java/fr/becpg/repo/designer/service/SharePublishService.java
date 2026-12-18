package fr.becpg.repo.designer.service;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.commons.io.IOUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.extensions.config.ConfigService;
import org.springframework.extensions.surf.RequestContext;
import org.springframework.extensions.surf.ServletUtil;
import org.springframework.extensions.surf.exception.ConnectorServiceException;
import org.springframework.extensions.surf.support.ThreadLocalRequestContext;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.connector.Connector;
import org.springframework.extensions.webscripts.connector.ConnectorContext;
import org.springframework.extensions.webscripts.connector.HttpMethod;
import org.springframework.extensions.webscripts.connector.Response;

/**
 * <p>SharePublishService class.</p>
 *
 * @author matthieu
 */
public class SharePublishService implements ApplicationListener<ContextRefreshedEvent>  {

	/** Constant <code>XML=".xml"</code> */
	private static final String XML = ".xml";
	/** Constant <code>PUBLISHED_CONFIG_NAME="publishedConfigName"</code> */
	private static final String PUBLISHED_CONFIG_NAME = "publishedConfigName";
	/** Constant <code>PROPERTIES=".properties"</code> */
	private static final String PROPERTIES = ".properties";
	private static final String MESSAGES_DIR = "messages";
	private static final String CUSTOM_MESSAGES_PACKAGE = "alfresco.messages.custom.";
	private static final String[] CUSTOM_MESSAGES_PATH = { "shared", "classes", "alfresco", "messages", "custom" };
	private static final String CATALINA_BASE = "catalina.base";
	private static final String LANGUAGES_CONFIG = "Languages";
	private static final String UI_LANGUAGES_ELEMENT = "ui-languages";
	private static final String LOCALE_ATTRIBUTE = "locale";
	private static final String CONFIG_RESPONSE_TYPE = "config";
	/** Constant <code>FILE_SEPARATOR="System.getProperty(file.separator)"</code> */
	private static final String FILE_SEPARATOR = System.getProperty("file.separator");

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(SharePublishService.class);

	private String configPath;

	private ConfigService configService;
	
	/**
	 * <p>Setter for the field <code>configPath</code>.</p>
	 *
	 * @param configPath a {@link java.lang.String} object
	 */
	public void setConfigPath(String configPath) {
		this.configPath = configPath;
	}

	/**
	 * <p>Setter for the field <code>configService</code>.</p>
	 *
	 * @param configService a {@link org.springframework.extensions.config.ConfigService} object
	 */
	public void setConfigService(ConfigService configService) {
		this.configService = configService;
	}
	
	/** {@inheritDoc} */
	@Override
	public void onApplicationEvent(ContextRefreshedEvent event) {
		loadDiskMessages();
	}

	/**
	 * Registers, at startup, one resource bundle per base name found among the published messages files.
	 */
	private void loadDiskMessages() {
		Map<String, List<File>> groupedFiles = listMessagesFiles().stream()
				.collect(Collectors.groupingBy(f -> MessagesFileName.parse(f.getName()).baseName()));
		groupedFiles.forEach(this::registerBundle);
	}

	private List<File> listMessagesFiles() {
		File[] files = new File(configPath + FILE_SEPARATOR + MESSAGES_DIR).listFiles((dir, name) -> name.endsWith(PROPERTIES));
		return files == null ? List.of() : Arrays.asList(files);
	}

	/**
	 * Rebuilds the bundle of a base name from the published files and registers it, so that startup and
	 * publication serve the same messages.
	 *
	 * @param baseName the base name shared by the files
	 * @param files the published messages files of this base name
	 */
	private void registerBundle(String baseName, List<File> files) {
		try {
			String bundleName = createBundleWriter().write(baseName, files, new Date().getTime());
			logger.info("Register resource bundle: " + bundleName);
			I18NUtil.registerResourceBundle(CUSTOM_MESSAGES_PACKAGE + bundleName);
		} catch (IOException e) {
			logger.error("Error writing the resource bundle of " + baseName, e);
		}
	}

	private MessagesBundleWriter createBundleWriter() {
		List<String> uiLocales = configService.getConfig(LANGUAGES_CONFIG).getConfigElement(UI_LANGUAGES_ELEMENT).getChildren().stream()
				.map(c -> c.getAttribute(LOCALE_ATTRIBUTE)).toList();
		File classPathDir = Path.of(System.getProperty(CATALINA_BASE), CUSTOM_MESSAGES_PATH).toFile();
		return new MessagesBundleWriter(classPathDir, uiLocales, Locale.getDefault());
	}

	/**
	 * <p>publishDocument.</p>
	 *
	 * @param nodeRef a {@link java.lang.String} object
	 * @param fileName a {@link java.lang.String} object
	 * @param writeXml a {@link java.lang.Boolean} object
	 */
	public void publishDocument(String nodeRef, String fileName, Boolean writeXml) {
		if (fileName.endsWith(XML)) {
			publishXml(nodeRef, fileName, writeXml);
		} else if (fileName.endsWith(PROPERTIES) && publishProperties(nodeRef, fileName)) {
			String baseName = MessagesFileName.parse(fileName).baseName();
			List<File> files = listMessagesFiles().stream().filter(f -> MessagesFileName.parse(f.getName()).baseName().equals(baseName)).toList();
			loadAllMessages();
			registerBundle(baseName, files);
			loadAllMessages();
		}
	}

	private void loadAllMessages() {
		I18NUtil.getAllMessages();
		I18NUtil.getAllMessages(Locale.FRENCH);
		I18NUtil.getAllMessages(Locale.ENGLISH);
	}

	/**
	 * Publishes a messages file to the published messages directory. Publishing a root file also publishes its
	 * locale variants.
	 *
	 * @param nodeRef the node of the messages file
	 * @param fileName the name of the messages file
	 * @return true when the file has been published
	 */
	private boolean publishProperties(String nodeRef, String fileName) {
		JSONObject jsonResponse = alfrescoRequest(HttpMethod.POST, "/becpg/designer/model/publish?nodeRef=" + nodeRef + "&writeXml=false");
		if (!jsonResponse.has("type") || !jsonResponse.getString("type").equals(CONFIG_RESPONSE_TYPE)) {
			return false;
		}
		writeFileOnDisk(configPath + FILE_SEPARATOR + MESSAGES_DIR, fileName, jsonResponse.getString("content"));
		if (!MessagesFileName.parse(fileName).hasLocale()) {
			publishLocaleVariants(fileName);
		}
		return true;
	}

	private void publishLocaleVariants(String rootFileName) {
		JSONArray alfrescoConfigFiles = alfrescoRequest(HttpMethod.GET, "/becpg/designer/config/list").getJSONArray("items");
		for (int i = 0; i < alfrescoConfigFiles.length(); i++) {
			JSONObject alfrescoConfigFile = alfrescoConfigFiles.getJSONObject(i);
			String otherFileName = alfrescoConfigFile.getString("displayName");
			MessagesFileName otherMessagesFileName = MessagesFileName.parse(otherFileName);
			if (otherMessagesFileName.hasLocale() && otherMessagesFileName.rootFileName().equals(rootFileName)) {
				publishProperties(alfrescoConfigFile.getString("nodeRef"), otherFileName);
			}
		}
	}

	/**
	 * <p>publishXml.</p>
	 *
	 * @param nodeRef a {@link java.lang.String} object
	 * @param fileName a {@link java.lang.String} object
	 * @param writeXml a {@link java.lang.Boolean} object
	 */
	private void publishXml(String nodeRef, String fileName, Boolean writeXml) {
		JSONObject jsonResponse = alfrescoRequest(HttpMethod.POST, "/becpg/designer/model/publish?nodeRef=" + nodeRef + "&writeXml=" + writeXml);
		if (jsonResponse.has("type") && jsonResponse.getString("type").equals(CONFIG_RESPONSE_TYPE)) {
			if (fileName.endsWith(XML)) {
				if (jsonResponse.has(PUBLISHED_CONFIG_NAME)) {
					deleteFileOnDisk(configPath, jsonResponse.getString(PUBLISHED_CONFIG_NAME));
				}
				writeFileOnDisk(configPath, fileName, jsonResponse.getString("content"));
			}
		}
	}

	/**
	 * <p>unpublishDocument.</p>
	 *
	 * @param nodeRef a {@link java.lang.String} object
	 * @param fileName a {@link java.lang.String} object
	 */
	public void unpublishDocument(String nodeRef, String fileName) {
		JSONObject jsonResponse = alfrescoRequest(HttpMethod.POST, "/becpg/designer/model/unpublish?nodeRef=" + nodeRef);
		if (jsonResponse.has("type") && jsonResponse.getString("type").equals(CONFIG_RESPONSE_TYPE)) {
			if (fileName.endsWith(XML)) {
				deleteFileOnDisk(configPath, fileName);
			} else if (fileName.endsWith(PROPERTIES)) {
				deleteFileOnDisk(configPath + FILE_SEPARATOR + MESSAGES_DIR, fileName);
			}
		}
	}

	/**
	 * <p>cleanConfig.</p>
	 */
	public void cleanConfig() {
		cleanConfigFromPath(configPath);
		cleanConfigFromPath(configPath + FILE_SEPARATOR + MESSAGES_DIR);
		configService.reset();
	}

	/**
	 * <p>cleanConfigFromPath.</p>
	 *
	 * @param path a {@link java.lang.String} object
	 */
	@SuppressWarnings("unchecked")
	private void cleanConfigFromPath(String path) {
		File configDir = new File(path);
		if (configDir.exists()) {
			File[] shareConfigFiles = configDir.listFiles();
			if (shareConfigFiles.length > 0) {
				JSONObject jsonResponse = alfrescoRequest(HttpMethod.GET, "/becpg/designer/config/list");
				JSONArray alfrescoConfigFiles = jsonResponse.getJSONArray("items");
				for (File shareConfigFile : shareConfigFiles) {
					if (shareConfigFile.isFile()) {
						String shareConfigFileName = shareConfigFile.getName();
						if (alfrescoConfigFiles.toList().stream().noneMatch(i -> ((Map<String, Object>) i).get("displayName").equals(shareConfigFileName))) {
							deleteFileOnDisk(path, shareConfigFileName);
						}
					}
				}
			}
		}
	}

	/**
	 * <p>deleteFileOnDisk.</p>
	 *
	 * @param path a {@link java.lang.String} object
	 * @param fileName a {@link java.lang.String} object
	 */
	private void deleteFileOnDisk(String path, String fileName) {
		File configDir = new File(path);
		if (configDir.exists()) {
			path = path + FILE_SEPARATOR + fileName;
			File file = new File(path);
			logger.info("Deleting file at path " + path + ", exists ? " + file.exists());
			if (file.exists() && !file.delete()) {
				logger.error("Cannot delete file: " + file.getName());
			}
		}
	}

	/**
	 * <p>alfrescoRequest.</p>
	 *
	 * @param method a {@link org.springframework.extensions.webscripts.connector.HttpMethod} object
	 * @param url a {@link java.lang.String} object
	 * @return a {@link org.json.JSONObject} object
	 */
	private JSONObject alfrescoRequest(HttpMethod method, String url) {
		try {
			RequestContext rc = ThreadLocalRequestContext.getRequestContext();
			Connector conn = rc.getServiceRegistry().getConnectorService().getConnector("alfresco", rc.getUserId(), ServletUtil.getSession());
			ConnectorContext ctx = new ConnectorContext();
			ctx.setMethod(method);
			Response response = conn.call(url, ctx);
			if (response.getStatus().getCode() == Status.STATUS_OK) {
				return new JSONObject(response.getResponse());
			}
			throw new WebScriptException("Response status is not OK for url: " + url);
		} catch (ConnectorServiceException e) {
			logger.error(e.getMessage(), e);
			throw new WebScriptException(e.getMessage());
		}
	}

	/**
	 * <p>writeFileOnDisk.</p>
	 *
	 * @param path a {@link java.lang.String} object
	 * @param fileName a {@link java.lang.String} object
	 * @param content a {@link java.lang.String} object
	 */
	private void writeFileOnDisk(String path, String fileName, String content) {
		File configDir = new File(path);
		if (!configDir.exists()) {
			configDir.mkdirs();
		}
		path = path + FILE_SEPARATOR + fileName;
		logger.info("Write designer file: " + path);
		try {
			File file = new File(path);
			if (file.exists() || file.createNewFile()) {
				try (InputStream in = new ByteArrayInputStream(content.getBytes());
						OutputStream out = new FileOutputStream(file)) {
					IOUtils.copy(in, out);
				}
			}
		} catch (IOException e) {
			logger.error(e, e);
		}
	}

}
