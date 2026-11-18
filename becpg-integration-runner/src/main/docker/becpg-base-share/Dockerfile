FROM ${docker.share.image}:${alfresco.share.docker.version}

USER root

# Same JDK and JVM flags as becpg-base-core, see there.
COPY --from=${docker.jdk.image} /opt/java/openjdk /opt/java/openjdk
ENV JAVA_HOME=/opt/java/openjdk \
    PATH=/opt/java/openjdk/bin:$PATH \
    JDK_JAVA_OPTIONS="-XX:+UseCompactObjectHeaders -XX:-UseBASE64Intrinsics"

ENV TOMCAT_DIR=/usr/local/tomcat

ARG GROUPNAME=Alfresco
ARG GROUPID=1000
ARG IMAGEUSERNAME=alfresco
ARG USERID=33000

ENV NEXUS=https://artifacts.alfresco.com/nexus/content/groups/public
ENV TOMCAT_DIR=/usr/local/tomcat

COPY tomcat/server.xml $TOMCAT_DIR/conf/server.xml
COPY tomcat/share.xml $TOMCAT_DIR/conf/Catalina/localhost/
COPY becpg/classes $TOMCAT_DIR/shared/classes

RUN dnf update -y && dnf clean all && \
    chmod +x /usr/local/tomcat/shared/classes/alfresco/substituter.sh

RUN mkdir -p ${TOMCAT_DIR}/shared/classes/alfresco/messages/custom && \
    chown -R ${USERID}:${GROUPID} ${TOMCAT_DIR}/shared/classes/alfresco/messages && \
    chmod -R g+w ${TOMCAT_DIR}/shared/classes/alfresco/messages

RUN mkdir -p ${TOMCAT_DIR}/data
      

RUN printf '\n# No bundled jar declares a TLD or a ServletContainerInitializer, so scanning\n# them on every startup is pure cost. Overrides the default lists above.\n# The OOTBee support tools register a servlet (Share log download) and a filter\n# (repository CSRF) by annotation, so their jars are still scanned.\n# Static resources under META-INF/resources are only served from scanned jars:\n# becpg-artworks-share ships the annotation and signature document library actions.\ntomcat.util.scan.StandardJarScanFilter.jarsToSkip=*\ntomcat.util.scan.StandardJarScanFilter.jarsToScan=support-tools-*.jar,becpg-artworks-share-*.jar\n' >> $TOMCAT_DIR/conf/catalina.properties && \
         mkdir -p ${TOMCAT_DIR}/conf/Catalina/localhost && \
         groupadd -g ${GROUPID} ${GROUPNAME} && \
         useradd -u ${USERID} -G ${GROUPNAME} ${IMAGEUSERNAME} && \
         chgrp -R ${GROUPNAME} ${TOMCAT_DIR} && \
         chmod g+rx ${TOMCAT_DIR}/conf && \
         chmod -R g+r ${TOMCAT_DIR}/conf && \
         chmod -R g+w ${TOMCAT_DIR}/shared/classes/alfresco/web-extension && \
         find ${TOMCAT_DIR}/webapps -type d -exec chmod 0750 {} \; && \
         find ${TOMCAT_DIR}/webapps -type f -exec chmod 0640 {} \; && \
         chmod -R g+r ${TOMCAT_DIR}/webapps && \
         chmod g+r ${TOMCAT_DIR}/conf/Catalina && \
         chmod g+rwx ${TOMCAT_DIR}/data && \
         chmod g+rwx ${TOMCAT_DIR}/logs && \
         chmod o-w ${TOMCAT_DIR}/logs && \
         chmod g+rwx ${TOMCAT_DIR}/temp && \
         chmod g+rwx ${TOMCAT_DIR}/work && \
         chmod o-w ${TOMCAT_DIR}/work && \
         chmod 664 ${TOMCAT_DIR}/alfresco-mmt/alfresco-mmt-*.jar && \
         find /licenses -type d -exec chmod 0755 {} \; && \
         find /licenses -type f -exec chmod 0644 {} \;