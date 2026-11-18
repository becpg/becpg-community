FROM ${docker.acs.image}:${alfresco.platform.version}
# CVE-2026-114938 (Java4Shell): turns off the AVX-512 Base64 decoder intrinsic until the
# base image ships a fixed JDK. JDK_JAVA_OPTIONS is read by the java launcher itself, so
# no JAVA_OPTS or CATALINA_OPTS override of a deployment can drop it.
ENV JDK_JAVA_OPTIONS="-XX:-UseBASE64Intrinsics"

ENV TOMCAT_DIR=/usr/local/tomcat \
    NEXUS=https://artifacts.alfresco.com/nexus/content/groups/public \
    AOS_VERSION=${alfresco.aos.version} \
    MYSQL_CONNECTOR=${mysql.connector.version}

ARG GROUPNAME=Alfresco
ARG GROUPID=1000
ARG IMAGEUSERNAME=alfresco
ARG USERID=33000

USER root

RUN dnf update -y && dnf clean all && \
    curl --silent --location \
      https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/${MYSQL_CONNECTOR}/mysql-connector-j-${MYSQL_CONNECTOR}.jar \
      -o $TOMCAT_DIR/lib/mysql-connector-j-${MYSQL_CONNECTOR}.jar && \
    rm $TOMCAT_DIR/lib/postgres* && \
    \
    curl --silent --location \
      ${NEXUS}/org/alfresco/aos-module/alfresco-aos-module/${AOS_VERSION}/alfresco-aos-module-${AOS_VERSION}.amp \
      -o $TOMCAT_DIR/amps/alfresco-aos-core-${AOS_VERSION}.amp && \
    java -jar $TOMCAT_DIR/alfresco-mmt/alfresco-mmt*.jar install $TOMCAT_DIR/amps/ $TOMCAT_DIR/webapps/alfresco -force -nobackup -directory && \
    rm $TOMCAT_DIR/amps/alfresco-aos-core-${AOS_VERSION}.amp && \
    rm -rf /var/cache/apt/* /tmp/* /var/tmp/*

COPY tomcat/server.xml $TOMCAT_DIR/conf/server.xml 
COPY becpg/classes $TOMCAT_DIR/shared/classes

RUN printf '\n# No bundled jar declares a TLD or a ServletContainerInitializer, so scanning\n# them on every startup is pure cost. Overrides the default lists above.\n# The OOTBee support tools register a servlet (Share log download) and a filter\n# (repository CSRF) by annotation, so their jars are still scanned.\ntomcat.util.scan.StandardJarScanFilter.jarsToSkip=*\ntomcat.util.scan.StandardJarScanFilter.jarsToScan=support-tools-*.jar\n' >> $TOMCAT_DIR/conf/catalina.properties && \
    printf '\n// Spring reads this flag on every CGLIB proxy creation. Grant it globally so that\n// calls whose stack holds code outside the AllPermission code bases do not log an\n// AccessControlException under the Tomcat security manager.\ngrant {\n    permission java.util.PropertyPermission "spring.aot.enabled", "read";\n};\n' >> $TOMCAT_DIR/conf/catalina.policy && \
    rm -rf $TOMCAT_DIR/amps/* && \
    mkdir -p ${TOMCAT_DIR}/data && \
    rm -rf $TOMCAT_DIR/alf_data && \
    \
    chgrp -R ${GROUPNAME} ${TOMCAT_DIR} && \
    chmod g+rx ${TOMCAT_DIR}/conf && \
    chmod -R g+r ${TOMCAT_DIR}/conf && \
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

ENV JAVA_OPTS="-Ddir.root=/usr/local/tomcat/data -Dfile.encoding=UTF-8 -Dxml.disableEntityExpansion=true -Djavax.xml.accessExternalDTD=\"\" -Djavax.xml.accessExternalSchema=\"\" -XX:+ExitOnOutOfMemoryError -XX:+AlwaysPreTouch -XX:+UseG1GC -XX:+DisableExplicitGC -XX:MaxGCPauseMillis=200 -XX:+ParallelRefProcEnabled -Xss512k -XX:+UseStringDeduplication"

