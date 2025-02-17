/*
 * sonarqube-community-cluster-plugin
 * Copyright (C) 2009-2025 dumasd
 * wukai213@gmail.com
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the Sonar Source-Available License Version 1, as published by SonarSource SA.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the Sonar Source-Available License for more details.
 *
 * You should have received a copy of the Sonar Source-Available License
 * along with this program; if not, see https://sonarsource.com/license/ssal/
 */
package io.github.dumasd.sonar.plugin.cluster;

import com.hazelcast.cluster.Cluster;
import com.hazelcast.cluster.MemberSelector;
import com.hazelcast.cp.IAtomicReference;
import io.github.dumasd.sonar.plugin.utils.ConfigurationUtils;
import org.slf4j.Logger;
import org.sonar.api.config.Configuration;
import org.sonar.process.ProcessId;
import org.sonar.process.cluster.hz.DistributedAnswer;
import org.sonar.process.cluster.hz.DistributedCall;
import org.sonar.process.cluster.hz.DistributedCallback;
import org.sonar.process.cluster.hz.HazelcastMember;
import org.sonar.process.cluster.hz.HazelcastMemberBuilder;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.stream.Collectors;

import static org.sonar.process.ProcessProperties.Property.CLUSTER_ENABLED;
import static org.sonar.process.ProcessProperties.Property.CLUSTER_HZ_HOSTS;
import static org.sonar.process.ProcessProperties.Property.CLUSTER_KUBERNETES;
import static org.sonar.process.ProcessProperties.Property.CLUSTER_NODE_HOST;
import static org.sonar.process.ProcessProperties.Property.CLUSTER_NODE_NAME;
import static org.sonar.process.cluster.hz.JoinConfigurationType.KUBERNETES;
import static org.sonar.process.cluster.hz.JoinConfigurationType.TCP_IP;

public abstract class AbstractHazelcastMember implements HazelcastMember {

  private static final Logger LOG =
      org.slf4j.LoggerFactory.getLogger(AbstractHazelcastMember.class);

  private final Configuration configuration;
  private final HazelcastMember hazelcastMember;

  protected AbstractHazelcastMember(Configuration configuration) {
    this.configuration = configuration;
    this.hazelcastMember = createHazelcastMember();
  }

  protected abstract int getHzPort();

  protected abstract ProcessId getProcessId();

  protected HazelcastMember getHazelcastMember() {
    if (hazelcastMember == null) {
      throw new IllegalStateException("Cluster is not supported");
    }
    return hazelcastMember;
  }

  @Override
  public <E> IAtomicReference<E> getAtomicReference(String s) {
    return getHazelcastMember().getAtomicReference(s);
  }

  @Override
  public <K, V> Map<K, V> getReplicatedMap(String s) {
    return getHazelcastMember().getReplicatedMap(s);
  }

  @Override
  public UUID getUuid() {
    return getHazelcastMember().getUuid();
  }

  @Override
  public Set<UUID> getMemberUuids() {
    return getHazelcastMember().getMemberUuids();
  }

  @Override
  public Lock getLock(String s) {
    return getHazelcastMember().getLock(s);
  }

  @Override
  public long getClusterTime() {
    return getHazelcastMember().getClusterTime();
  }

  @Override
  public Cluster getCluster() {
    return getHazelcastMember().getCluster();
  }

  @Override
  public <T> DistributedAnswer<T> call(
      DistributedCall<T> distributedCall, MemberSelector memberSelector, long l)
      throws InterruptedException {
    return getHazelcastMember().call(distributedCall, memberSelector, l);
  }

  @Override
  public <T> void callAsync(
      DistributedCall<T> distributedCall,
      MemberSelector memberSelector,
      DistributedCallback<T> distributedCallback) {
    getHazelcastMember().callAsync(distributedCall, memberSelector, distributedCallback);
  }

  @Override
  public void close() {
    getHazelcastMember().close();
  }

  private HazelcastMember createHazelcastMember() {

    boolean clusterEnabled =
        ConfigurationUtils.getBoolean(
            configuration,
            CLUSTER_ENABLED.getKey(),
            Boolean.parseBoolean(CLUSTER_ENABLED.getDefaultValue()));

    int hzPort = getHzPort();
    ProcessId processId = getProcessId();

    LOG.info(
        "Create HazelcastMember. clusterEnabled: {}, hzPort: {}, ProcessId: {}",
        clusterEnabled,
        hzPort,
        processId);

    if (!clusterEnabled) {
      return null;
    }

    String nodeHost = ConfigurationUtils.getNonNull(configuration, CLUSTER_NODE_HOST.getKey());
    String hzHosts = ConfigurationUtils.getNonNull(configuration, CLUSTER_HZ_HOSTS.getKey());
    String clusterNodeName =
        ConfigurationUtils.getNonNull(configuration, CLUSTER_NODE_NAME.getKey());

    boolean isRunningOnKubernetes =
        ConfigurationUtils.getBoolean(
            configuration,
            CLUSTER_KUBERNETES.getKey(),
            Boolean.parseBoolean(CLUSTER_KUBERNETES.getDefaultValue()));

    HazelcastMemberBuilder builder =
        new HazelcastMemberBuilder(isRunningOnKubernetes ? KUBERNETES : TCP_IP)
            .setNetworkInterface(nodeHost)
            .setMembers(hzHosts)
            .setNodeName(clusterNodeName)
            .setPort(hzPort)
            .setProcessId(processId);

    return builder.build();
  }
}
