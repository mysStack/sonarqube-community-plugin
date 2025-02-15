#!/bin/bash
# 构建镜像
set -ex

# project compile
mvn license:format
mvn clean package
mvn -pl sonarqube-community-cluster-plugin sonar-packaging:sonar-plugin

#export IMAGE_REPO_USERNAME=user
#export IMAGE_REPO_PASSWORD=1234
#export IMAGE_REPO_PROTOCOL=https
#export IMAGE_REPO=repo.local

export SONAR_VERSION=25.2.0.102705

# build image
docker login -u ${IMAGE_REPO_USERNAME} -p ${IMAGE_REPO_PASSWORD} ${IMAGE_REPO_PROTOCOL}://${IMAGE_REPO}

docker buildx build --platform linux/arm64,linux/amd64 \
  --build-arg SONAR_VERSION=${SONAR_VERSION} \
  -t ${IMAGE_REPO}/sonarqube:${SONAR_VERSION} \
  -f Dockerfile --push .
