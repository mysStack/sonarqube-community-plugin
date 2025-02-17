FROM docker.io/ubuntu:24.04
LABEL maintainer="wukai213@gmail.com"

# install Java
# install essential tools
ARG JDK_VERSION=17
RUN apt-get update && \
    apt-get dist-upgrade -y && \
    apt-get install -y --no-install-recommends wget zip unzip && \
    apt-get install -y --no-install-recommends openjdk-${JDK_VERSION}-jdk && \
    apt-get clean && rm -rf /var/lib/apt/lists/*

# install sonarqube
ARG SONAR_VERSION=25.2.0.102705
WORKDIR /opt
RUN wget https://binaries.sonarsource.com/Distribution/sonarqube/sonarqube-${SONAR_VERSION}.zip && \
    unzip sonarqube-*.zip && \
    mkdir sonarqube && \
    mv sonarqube-*/* sonarqube && \
    rm -rf sonarqube-*.zip

# add jars
#COPY extensions/plugins/* /opt/sonarqube/extensions/plugins
COPY sonarqube-community-cluster-plugin/target/*.jar /opt/sonarqube/extensions/plugins

RUN chown -R 1000:1000 /opt/sonarqube

USER 1000
RUN chmod -R 754 /opt/sonarqube && \
    rm -rf /opt/sonarqube/jres


# 启动 sonar
ENTRYPOINT ["/opt/sonarqube/bin/linux-x86-64/sonar.sh", "console"]
