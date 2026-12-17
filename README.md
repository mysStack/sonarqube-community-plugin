# SonarQube Community Plugin

## Single-instance CE workers for SonarQube Community 26.1

See the [standalone worker extension](sonarqube-community-worker-plugin/README.md) for build, configuration and rollback. Its build runs locally with JDK 21. The image and Helm instructions below apply only to the original cluster plugin.

## Build Image

```shell
# Set image repository info
export IMAGE_REPO_USERNAME=user
export IMAGE_REPO_PASSWORD=1234
export IMAGE_REPO_PROTOCOL=https
export IMAGE_REPO=repo.local

# Package, build image and push to the repository
./build.sh
```

## Helm Deploy

Before deploy sonarqube community cluster, you must prepare the `elasticsearch` and `database` cluster.

```shell

helm upgrade -i -n monitoring sonarqube ./helm-chart -f helm-cluster-values.yaml
```
