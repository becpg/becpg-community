package fr.becpg.repo.solr;

import org.alfresco.repo.search.TypeIndexFilter;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Type filter of the Solr tracking: indexes again the types listed in {@code beCPG.solr.enableIndexForTypes} among
 * those the filter ignores.
 *
 * @author matthieu
 * @deprecated since 26.3.0: only the Solr tracking reads it. OpenSearch is the default search engine, fed by
 *             becpg-search-indexer, whose excluded types come from {@code becpg-excluded-types.txt}; Solr is kept only
 *             for the migration and the zero-downtime reindex of the SaaS, and this filter goes away with it.
 */
@Deprecated(since = "26.3.0", forRemoval = true)
public class BeCPGIndexFilter extends TypeIndexFilter {

	/** Constant <code>CONF_KEY="beCPG.solr.enableIndexForTypes"</code> */
	private static final String CONF_KEY = "beCPG.solr.enableIndexForTypes";
	
	/** Constant <code>logger</code> */
	private static Log logger = LogFactory.getLog(BeCPGIndexFilter.class);
	
	
	SystemConfigurationService systemConfigurationService;

	
	
	 /**
	  * <p>Setter for the field <code>systemConfigurationService</code>.</p>
	  *
	  * @param systemConfigurationService a {@link fr.becpg.repo.system.SystemConfigurationService} object
	  */
	 public void setSystemConfigurationService(SystemConfigurationService systemConfigurationService) {
		this.systemConfigurationService = systemConfigurationService;
	}


	/** {@inheritDoc} */
    @Override
	public boolean shouldBeIgnored(QName nodeType)
	    {
    		boolean ret = super.shouldBeIgnored(nodeType);
    	
			if(ret && systemConfigurationService.confValue(CONF_KEY).contains(nodeType.toPrefixString(namespaceService))) {
				ret = false;
			}
			
			if(ret) {
				logger.info("Ignore index for type : "+nodeType);
			}
			
			
	        return ret;
	    }
}
