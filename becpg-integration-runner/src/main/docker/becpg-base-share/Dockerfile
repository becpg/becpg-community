FROM ${docker.share.image}:${alfresco.share.docker.version}
# CVE-2026-114938 (Java4Shell): turns off the AVX-512 Base64 decoder intrinsic until the
# base image ships a fixed JDK. JDK_JAVA_OPTIONS is read by the java launcher itself, so
# no JAVA_OPTS or CATALINA_OPTS override of a deployment can drop it.
ENV JDK_JAVA_OPTIONS="-XX:-UseBASE64Intrinsics"


USER root

ENV NEXUS=https://artifacts.alfresco.com/nexus/content/groups/public
ENV SUPPORT_TOOLS_VERSION=${becpg.supporttools.version}
ENV TOMCAT_DIR=/usr/local/tomcat
ENV I18_VERSION=${becpg.i18n.version}

#Support tools
RUN curl --silent --location \
      https://storage.googleapis.com/becpg-repo/addons/support-tools-share-${SUPPORT_TOOLS_VERSION}.amp  \
      -o $TOMCAT_DIR/amps_share/support-tools-share-${SUPPORT_TOOLS_VERSION}.amp && \
    java -jar $TOMCAT_DIR/alfresco-mmt/alfresco-mmt*.jar install $TOMCAT_DIR/amps_share/ webapps/share -nobackup -directory && \
    rm $TOMCAT_DIR/amps_share/support-tools-share-${SUPPORT_TOOLS_VERSION}.amp  

# I18N
RUN curl --silent --location \
     https://storage.googleapis.com/becpg-repo/addons/share-becpg-i18n-${I18_VERSION}.jar  \
     -o $TOMCAT_DIR/webapps/share/WEB-INF/lib/share-becpg-i18n-${I18_VERSION}.jar 
      
COPY tomcat/server.xml $TOMCAT_DIR/conf/server.xml
COPY tomcat/share.xml $TOMCAT_DIR/conf/Catalina/localhost/
COPY becpg/classes $TOMCAT_DIR/shared/classes

RUN dnf update -y && dnf clean all && \
    chmod +x /usr/local/tomcat/shared/classes/alfresco/substituter.sh
RUN mkdir -p ${TOMCAT_DIR}/data

RUN rm -rf  $TOMCAT_DIR/amps_share/*
