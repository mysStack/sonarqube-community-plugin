# SonarQube Cluster Helm Chart

```shell
# 测试helm-chart
helm upgrade -i test-release ./helm-chart \
  --namespace test \
  --create-namespace \
  --set gateway.enabled=true \
  --set gateway.skipAPIVersionCheck=true \
  --set "gateway.parentRefs[0].name=my-gateway" \
  --set "gateway.hostnames[0]=sonar.example.com"
  
```

