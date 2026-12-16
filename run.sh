#!/bin/bash

echo -e "\e[38;2;0;255;189m888                 \e[38;2;0;92;102m.d8888b.  8888888b.   .d8888b. \e[38;2;0;255;189m" 
echo -e "888                \e[38;2;0;92;102md88P  Y88b 888   Y88b d88P  Y88b\e[38;2;0;255;189m" 
echo -e "888                \e[38;2;0;92;102m888    888 888    888 888    888\e[38;2;0;255;189m" 
echo -e "88888b.   .d88b.   \e[38;2;0;92;102m888        888   d88P 888       \e[38;2;0;255;189m" 
echo -e "888 \"88b d8P  Y8b  \e[38;2;0;92;102m888        8888888P\"  888  88888\e[38;2;0;255;189m" 
echo -e "888  888 88888888  \e[38;2;0;92;102m888    888 888        888    888\e[38;2;0;255;189m" 
echo -e "888 d88P Y8b.      \e[38;2;0;92;102mY88b  d88P 888        Y88b  d88P\e[38;2;0;255;189m" 
echo -e "88888P\"   \"Y8888    \e[38;2;0;92;102m\"Y8888P\"  888         \"Y8888P88\e[0m" 
echo -e " \e[91mCopyright (C) 2010-2026 beCPG.\e[0m"

set -e

export COMPOSE_FILE_PATH=${PWD}/becpg-integration-runner/target/docker-compose.yml
export MVN_EXEC="${PWD}/mvnw"
# One compose project, hence one set of volumes, per beCPG line: a newer MySQL upgrades its volume in place
# and an older line can no longer start on it.
BECPG_LINE_VERSION=$(sed -n 's:.*<becpg.version>\(.*\)</becpg.version>.*:\1:p' pom.xml | head -1)
export BECPG_VERSION_PROFILE="becpg_${BECPG_LINE_VERSION//./_}"
export EXTRA_ENV="-T 8 -Dmaven.threads.useForkedJvm=false -Dmaven.yuicompressor.skip=true"


if [ -f .env ]; then
  . .env
fi

if [ ! -f docker-compose.override.yml ] && [ -f docker-compose.override.yml.sample ]; then
  echo "docker-compose.override.yml not found, copying from sample..."
  cp docker-compose.override.yml.sample docker-compose.override.yml
fi

case "$2" in
  branch)
    BECPG_VERSION_PROFILE=$(echo "$BECPG_VERSION_PROFILE" | sed 's/\//_/g; s/\./-/g')
    BRANCH_NAME=$(echo "$(git rev-parse --abbrev-ref HEAD)" | sed 's/\//_/g; s/\./-/g')
    export BECPG_VERSION_PROFILE="${BECPG_VERSION_PROFILE}_${BRANCH_NAME}"
    ;;
  *)
    ;;
esac

start() {
   	 	docker compose -p $BECPG_VERSION_PROFILE -f $COMPOSE_FILE_PATH -f docker-compose.override.yml up -d --remove-orphans
}

start_test() {
   	 	docker compose -p becpg_test -f $COMPOSE_FILE_PATH up -d --remove-orphans
}

pull() {
   	 	docker compose -p $BECPG_VERSION_PROFILE -f $COMPOSE_FILE_PATH -f docker-compose.override.yml pull 
}

down() {
    if [ -f $COMPOSE_FILE_PATH ]; then
        docker compose -p $BECPG_VERSION_PROFILE -f $COMPOSE_FILE_PATH  -f docker-compose.override.yml down
    fi
    # Fix root-owned folders created by Docker containers
    if [ -d becpg-integration-runner/target ]; then
        docker run --rm -v ${PWD}:/workspace -w /workspace alpine chown -R $(id -u):$(id -g) becpg-integration-runner/target || true
    fi
    if [ -d becpg-enterprise/distribution/target ]; then
        docker run --rm -v ${PWD}:/workspace -w /workspace alpine chown -R $(id -u):$(id -g) becpg-enterprise/distribution/target || true
    fi

	if [ -d becpg-enterprise ]; then
	    cd becpg-enterprise
	   	 $MVN_EXEC clean validate $EXTRA_ENV -DskipTests=true -Dbecpg.dockerbuild.name="enterprise-test"
	    cd ..
   	else
   	 $MVN_EXEC clean validate $EXTRA_ENV -DskipTests=true -Dbecpg.dockerbuild.name="test"
    fi 
}

down_test() {
    if [ -f $COMPOSE_FILE_PATH ]; then
        docker compose -p becpg_test -f $COMPOSE_FILE_PATH  down -v
    fi
    # Fix root-owned folders created by Docker containers
    if [ -d becpg-integration-runner/target ]; then
        docker run --rm -v ${PWD}:/workspace -w /workspace alpine chown -R $(id -u):$(id -g) becpg-integration-runner/target || true
    fi
    if [ -d becpg-enterprise/distribution/target ]; then
        docker run --rm -v ${PWD}:/workspace -w /workspace alpine chown -R $(id -u):$(id -g) becpg-enterprise/distribution/target || true
    fi

	if [ -d becpg-enterprise ]; then
	    cd becpg-enterprise
	   	 $MVN_EXEC clean validate $EXTRA_ENV -DskipTests=true -Dbecpg.dockerbuild.name="enterprise-test"
	    cd ..
   	else
   	 $MVN_EXEC clean validate $EXTRA_ENV -DskipTests=true -Dbecpg.dockerbuild.name="test"
    fi 
}

deploy_java(){
	MODULE=${1:-becpg-plm/becpg-plm-core}
	echo "Compiling module: $MODULE"
	$MVN_EXEC compile -pl $MODULE -am $EXTRA_ENV -DskipTests=true -Dmaven.build.cache.enabled=false
	echo "Done. Classes reloaded via hotswap volume mounts."
}

DEV_CORE_MODULES="becpg-core becpg-project/becpg-project-core becpg-designer/becpg-designer-core becpg-plm/becpg-plm-core"
DEV_TEST_MODULE=becpg-integration-runner
DEV_TEST_JAR_DIR=becpg-integration-runner/target/becpg-test-core/extensions
DEV_CORE_LIB=/usr/local/tomcat/webapps/alfresco/WEB-INF/lib

# Rebuilds the core modules only (no Share, no image), swaps them into the running core container
# under the exact file names the image already holds, then restarts that container alone.
# Java code and classpath resources are covered; AMP config/web files still need build_start.
deploy_dev(){
	CONTAINER=$BECPG_VERSION_PROFILE-becpg-1
	if [ "$(docker inspect -f '{{.State.Running}}' $CONTAINER 2>/dev/null)" != "true" ]; then
		echo "Container $CONTAINER is not running, use './run.sh build_start' first."
		return 1
	fi
	START=$(date +%s)

	if [ -d becpg-enterprise ]; then
		REACTOR_DIR=becpg-enterprise
		MODULE_PREFIX=../
	else
		REACTOR_DIR=.
		MODULE_PREFIX=
	fi
	PROJECTS=$(for m in $DEV_CORE_MODULES $DEV_TEST_MODULE; do printf '%s%s,' "$MODULE_PREFIX" "$m"; done)
	(cd $REACTOR_DIR && $MVN_EXEC package -q $EXTRA_ENV -pl "${PROJECTS%,}" -am -DskipTests=true \
		-Djacoco.skip=true -Dcheckstyle.skip=true) || return 1

	JARS="$(for m in $DEV_CORE_MODULES; do ls -t $m/target/$(basename $m)-*.jar | head -1; done) $(ls -t $DEV_TEST_JAR_DIR/$DEV_TEST_MODULE-*-tests.jar | head -1)"
	for JAR in $JARS; do
		NAME=$(basename $JAR)
		if ! docker exec $CONTAINER test -f $DEV_CORE_LIB/$NAME; then
			echo "$NAME is not deployed in $CONTAINER (version changed?), use './run.sh build_start'."
			return 1
		fi
	done
	for JAR in $JARS; do
		docker cp -q $JAR $CONTAINER:$DEV_CORE_LIB/$(basename $JAR)
	done

	docker restart $CONTAINER > /dev/null
	echo "Jars swapped, waiting for $CONTAINER to answer..."
	until [ "$(curl -s -o /dev/null -w '%{http_code}' -m 2 http://localhost:8080/alfresco/service/becpg/check)" = "200" ]; do
		sleep 1
	done
	echo "Core ready in $(( $(date +%s) - START ))s"
}

deploy_fast(){

	#becpg-amp
	docker cp becpg-core/src/main/resources/alfresco/templates/. $BECPG_VERSION_PROFILE-becpg-1:/usr/local/tomcat/webapps/alfresco/WEB-INF/classes/alfresco/templates
	docker cp becpg-plm/becpg-plm-core/src/main/resources/alfresco/templates/. $BECPG_VERSION_PROFILE-becpg-1:/usr/local/tomcat/webapps/alfresco/WEB-INF/classes/alfresco/templates
	
	#becpg-share
	docker cp becpg-share/src/main/assembly/web/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/
	docker cp becpg-share/src/main/resources/alfresco/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/WEB-INF/classes/alfresco/
	docker cp becpg-designer/becpg-designer-share/src/main/assembly/web/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/
	docker cp becpg-designer/becpg-designer-share/src/main/resources/alfresco/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/WEB-INF/classes/alfresco/
	docker cp becpg-project/becpg-project-share/src/main/assembly/web/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/
	docker cp becpg-project/becpg-project-share/src/main/resources/alfresco/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/WEB-INF/classes/alfresco/
	docker cp becpg-plm/becpg-plm-share/src/main/assembly/web/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/
	docker cp becpg-plm/becpg-plm-share/src/main/resources/alfresco/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/WEB-INF/classes/alfresco/
	docker cp becpg-plm/becpg-plm-share/src/main/assembly/config/alfresco/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/WEB-INF/classes/alfresco/
	if [ -d becpg-enterprise ]; then
	  docker cp becpg-enterprise/becpg-enterprise-share/src/main/assembly/web/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/
	  docker cp becpg-enterprise/becpg-enterprise-share/src/main/resources/alfresco/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/WEB-INF/classes/alfresco/
	fi
	
	if [ -d ../becpg-artworks/becpg-artworks-share ]; then
		docker cp ../becpg-artworks/becpg-artworks-share/src/main/assembly/web/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/
		docker cp ../becpg-artworks/becpg-artworks-share/src/main/resources/alfresco/. $BECPG_VERSION_PROFILE-becpg-share-1:/usr/local/tomcat/webapps/share/WEB-INF/classes/alfresco/
	fi
	
	wget --delete-after --http-user=admin --http-password=becpg --header=Accept-Charset:iso-8859-1,utf-8 --header=Accept-Language:en-us --post-data reset=on http://localhost:8180/share/page/index

}

purge() {
    docker compose -p $BECPG_VERSION_PROFILE -f  $COMPOSE_FILE_PATH down -v
}

build() {
   if [ -d becpg-enterprise ]; then
    cd becpg-enterprise
  	 $MVN_EXEC package $EXTRA_ENV -DskipTests=true  -Dmaven.build.cache.enabled=true -Djacoco.skip=true -Dcheckstyle.skip=true -Dbecpg.dockerbuild.name="enterprise-test"
     COMPOSE_FILE="./distribution/target/docker-compose-build-fast.yml"

      docker compose -f $COMPOSE_FILE build becpg-base-core
      docker compose -f $COMPOSE_FILE build becpg-base-share
      docker compose -f $COMPOSE_FILE build becpg-test-core
      docker compose -f $COMPOSE_FILE build becpg-test-share
      docker compose -f $COMPOSE_FILE build becpg-enterprise-test-core
      docker compose -f $COMPOSE_FILE build becpg-enterprise-test-share
     
   	 cd ..
   else
   	 $MVN_EXEC package $EXTRA_ENV -DskipTests=true -Dbecpg.dockerbuild.name="test"
   	 COMPOSE_FILE="./becpg-integration-runner/target/docker-compose-build.yml"

     docker compose -f $COMPOSE_FILE build becpg-base-core
     docker compose -f $COMPOSE_FILE build becpg-base-share
     docker compose -f $COMPOSE_FILE build becpg-test-core
     docker compose -f $COMPOSE_FILE build becpg-test-share
     
   fi 

}

install() {
  if [ -d becpg-enterprise ]; then
    cd becpg-enterprise
    $MVN_EXEC  clean install $EXTRA_ENV -DskipTests=true
    COMPOSE_FILE="./distribution/target/docker-compose-build.yml"
    
    # becpg-solr is deprecated since 26.3.0, still built for the migration to OpenSearch
    docker compose -f $COMPOSE_FILE build becpg-db becpg-solr becpg-mail becpg-ids becpg-http
    cd ..
   else
    $MVN_EXEC  clean install $EXTRA_ENV -DskipTests=true
    COMPOSE_FILE="./becpg-integration-runner/target/docker-compose-build.yml"
    
    # becpg-solr is deprecated since 26.3.0, still built for the migration to OpenSearch
    docker compose -f $COMPOSE_FILE build becpg-db becpg-solr
  fi
  
}

install_hotswap(){
	sudo mkdir -p /opt/hotswap
	HOTSWAP_JAR=/opt/hotswap/hotswap-agent.jar
	JBR_JAR=$(find /opt/hotswap/jvm -name "hotswap-agent.jar" 2>/dev/null | head -1)
	if [ -n "$JBR_JAR" ]; then
		sudo ln -sf "$JBR_JAR" "$HOTSWAP_JAR"
		echo "HotswapAgent linked from $JBR_JAR to $HOTSWAP_JAR"
	else
		sudo curl -sL https://github.com/HotswapProjects/HotswapAgent/releases/download/RELEASE-2.0.1/hotswap-agent-2.0.1.jar \
		     -o "$HOTSWAP_JAR"
		echo "HotswapAgent downloaded to $HOTSWAP_JAR"
	fi
	echo -e "\nHotswap is pre-configured in docker-compose.override.yml."
	echo -e "Run './run.sh build_start' to start with hotswap enabled."
	echo -e "Then use './run.sh deploy_java [module]' to recompile and reload classes."
}

tail() {
    docker compose -p $BECPG_VERSION_PROFILE -f $COMPOSE_FILE_PATH -f docker-compose.override.yml logs -f --tail=5000 becpg
}

test_profile() {
    export EXTRA_ENV="$EXTRA_ENV -DargLine=-XX:StartFlightRecording=disk=true,dumponexit=true,filename=\${project.build.directory}/recording.jfr,settings=profile"
    test
}

test() {
    $MVN_EXEC verify -B -ntp $EXTRA_ENV
}

reindex() {
    case ",${COMPOSE_PROFILES:-}," in
      *,solr,*) reindex_solr ;;
      *) reindex_opensearch ;;
    esac
}

# Full rewrite of the OpenSearch index by the one-shot reindexByIds job of the indexer (default engine since 26.3.0)
reindex_opensearch() {
    docker compose -p $BECPG_VERSION_PROFILE -f $COMPOSE_FILE_PATH -f docker-compose.override.yml run --rm --no-deps \
        -e ALFRESCO_REINDEX_JOBNAME=reindexByIds becpg-search-indexer
}

# Solr is deprecated since 26.3.0, kept for the migration only: COMPOSE_PROFILES=solr ./run.sh reindex
reindex_solr() {
    docker compose -p $BECPG_VERSION_PROFILE -f $COMPOSE_FILE_PATH -f docker-compose.override.yml stop solr
    docker compose  -p $BECPG_VERSION_PROFILE -f $COMPOSE_FILE_PATH -f docker-compose.override.yml rm -v solr
    docker volume rm ${BECPG_VERSION_PROFILE}_solr_data
    docker compose -p $BECPG_VERSION_PROFILE -f $COMPOSE_FILE_PATH -f docker-compose.override.yml up -d solr
}

upload_test() {
    TOKEN="${STATUS_AUTH_TOKEN:-status-auth-token}"
    HOST_ID="${STATUS_HOST_ID:-${USER}@$(hostname)}"
    VERSION="${BECPG_VERSION:-$(git describe --tags --abbrev=0 --always 2>/dev/null || echo "unknown") - $(git rev-parse --short HEAD 2>/dev/null || echo "unknown")}"
    ZIP_FILE="/tmp/failsafe-reports.zip"

    echo "Zipping failsafe reports..."
    rm -f "$ZIP_FILE"

    TARGET_DIR="./becpg-integration-runner/target"
    if [ ! -d "$TARGET_DIR" ]; then
        echo "Error: Target directory $TARGET_DIR does not exist!"
        return 1
    fi

    # Save original directory
    ORIG_DIR=$(pwd)
    cd "$TARGET_DIR" || return 1

    if [ ! -d "failsafe-reports" ]; then
        echo "Error: failsafe-reports directory not found! Please run your tests first."
        cd "$ORIG_DIR"
        return 1
    fi

    zip -r "$ZIP_FILE" failsafe-reports/ > /dev/null

    cd "$ORIG_DIR"

    echo "Uploading test results to Status for host: ${HOST_ID}..."
    STATUS_URL="https://status.becpg.fr/test-reports/upload"

	response=$(mktemp)
	
	http_code=$(curl -s \
	    -o "$response" \
	    -w "%{http_code}" \
	    -X POST \
	    -H "Authorization: ${TOKEN}" \
	    -F "file=@${ZIP_FILE}" \
	    -F "hostId=${HOST_ID}" \
	    -F "version=${VERSION}" \
	    "$STATUS_URL")
	
	body=$(cat "$response")
	rm "$response"
	
	if [ "$http_code" -eq 200 ]; then
	    echo "Upload completed successfully! (HTTP 200)"
	    [ -n "$body" ] && echo "$body"
	else
	    echo "Upload failed with HTTP response code: $http_code"
	    [ -n "$body" ] && echo "Response: $body"
	    echo "Please ensure the becpg-status application is running on $STATUS_URL and STATUS_AUTH_TOKEN contains a valid key"
	    return 1
	fi
}


case "$1" in
  install)
    install
    ;;
  install_hotswap)
    install_hotswap
    ;;  
  build_start)
    build
    start
    tail
    ;;
  build_test)
    build
    start_test
    test
    tail
    down_test
    ;;
  start)
    start
    tail
    ;;
  pull)
    pull
    start
    tail
    ;;
  stop)
    down
    ;;
  deploy_java)
    deploy_java $2
    ;;
  deploy_fast)
    deploy_fast
    ;;  
  deploy_dev)
    deploy_dev
    ;;
  purge)
    purge
    ;;
  tail)
    tail
    ;;
  test)
    test
    ;;
  reindex)
    reindex
    ;;
  upload_test)
    upload_test
    ;;
review)
    ./review/review-wizard.sh
    ;;
visualvm)
    jvisualvm --openjmx localhost:9091
    ;;
  *)
    echo "Usage: $0 {install|install_hotswap|build_start|build_test|start|stop|purge|tail|test|deploy_fast|deploy_dev|deploy_java [module]|visualvm|reindex|upload_test}"
esac
