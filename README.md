# SonarQube Community Plugin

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
