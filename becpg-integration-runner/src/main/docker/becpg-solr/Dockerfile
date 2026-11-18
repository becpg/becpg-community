FROM alfresco/alfresco-search-services:2.0.17
# CVE-2026-114938 (Java4Shell): turns off the AVX-512 Base64 decoder intrinsic until the
# base image ships a fixed JDK. JDK_JAVA_OPTIONS is read by the java launcher itself, so
# no JAVA_OPTS or CATALINA_OPTS override of a deployment can drop it.
ENV JDK_JAVA_OPTIONS="-XX:-UseBASE64Intrinsics"

ENV DIST_DIR=/opt/alfresco-search-services

USER root

RUN dnf update -y && dnf clean all && rm -rf /var/cache/dnf

USER solr

COPY rerank/solrcore.properties  $DIST_DIR/solrhome/templates/rerank/conf/
COPY rerank/solrconfig.xml  $DIST_DIR/solrhome/templates/rerank/conf/
COPY shared.properties $DIST_DIR/solrhome/conf/
COPY log4j.properties $DIST_DIR/logs/