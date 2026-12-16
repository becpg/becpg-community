# Deprecated since 26.3.0: OpenSearch (becpg-search-indexer) is the default search engine. Solr is kept only for
# the migration to OpenSearch and the zero-downtime reindex of the SaaS, and will be removed with it.
FROM alfresco/alfresco-search-services:2.0.24

ENV DIST_DIR=/opt/alfresco-search-services

USER root

RUN dnf update -y && dnf clean all && rm -rf /var/cache/dnf

USER solr

COPY rerank/solrcore.properties  $DIST_DIR/solrhome/templates/rerank/conf/
COPY rerank/solrconfig.xml  $DIST_DIR/solrhome/templates/rerank/conf/
COPY shared.properties $DIST_DIR/solrhome/conf/
COPY log4j.properties $DIST_DIR/logs/
COPY tracker_setup.sh $DIST_DIR/solr/bin/
USER root
RUN chmod 755 $DIST_DIR/solr/bin/tracker_setup.sh
USER solr

CMD $DIST_DIR/solr/bin/tracker_setup.sh $DIST_DIR/solr/bin/search_config_setup.sh "$DIST_DIR/solr/bin/solr start -f"
