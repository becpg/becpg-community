#!/bin/sh
# Deprecated since 26.3.0: OpenSearch (becpg-search-indexer) is the default search engine. Solr is kept only for
# the migration to OpenSearch and the zero-downtime reindex of the SaaS, and will be removed with it.
# Applies the tracker timings given in the environment to the core templates and to the cores already
# created, then starts Search Services. Only the integration test stack sets these variables: without
# them the image keeps the timings of solrcore.properties.
#
#   SOLR_TRACKER_CRON                    alfresco.cron, e.g. "0/2 * * * * ? *"
#   SOLR_TRACKER_COMMIT_INTERVAL         alfresco.commitInterval, in ms
#   SOLR_TRACKER_NEW_SEARCHER_INTERVAL   alfresco.newSearcherInterval, in ms
set -e

apply() {
  [ -z "$2" ] && return 0
  for file in "$DIST_DIR"/solrhome/templates/*/conf/solrcore.properties "$DIST_DIR"/solrhome/*/conf/solrcore.properties; do
    if [ -f "$file" ]; then
      sed -i "s|^$1=.*|$1=$2|" "$file"
    fi
  done
  echo "tracker setting $1=$2"
}

apply alfresco.cron "$SOLR_TRACKER_CRON"
apply alfresco.commitInterval "$SOLR_TRACKER_COMMIT_INTERVAL"
apply alfresco.newSearcherInterval "$SOLR_TRACKER_NEW_SEARCHER_INTERVAL"

exec "$@"
