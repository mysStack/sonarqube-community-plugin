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
package io.github.dumasd.sonar.plugin.ce;

import io.github.dumasd.sonar.plugin.utils.CommunityClusterConstants;
import org.sonar.api.server.ws.Request;
import org.sonar.api.server.ws.Response;
import org.sonar.api.server.ws.WebService;
import org.sonar.db.DbClient;
import org.sonar.db.DbSession;
import org.sonar.db.property.PropertyDto;
import org.sonar.server.ce.ws.CeWsAction;

public class SetWorkerCountAction implements CeWsAction {

  private static final String ACTION_WORKER_COUNT = "set_worker_count";
  private static final String PARAM_COUNT = "count";
  private static final int MAX_WORKER_COUNT = 10;

  private final DbClient dbClient;

  public SetWorkerCountAction(DbClient dbClient) {
    this.dbClient = dbClient;
  }

  @Override
  public void define(WebService.NewController controller) {
    WebService.NewAction action = controller.createAction(ACTION_WORKER_COUNT).setHandler(this);
    action.setPost(true);
    action.createParam(PARAM_COUNT).setRequired(true);
  }

  @Override
  public void handle(Request request, Response response) throws Exception {
    int count = request.mandatoryParamAsInt(PARAM_COUNT);
    if (count < 1 || count > MAX_WORKER_COUNT) {
      throw new IllegalArgumentException(
          String.format(
              "Worker count '%d' is invalid. It must be an integer strictly greater than 0 and less or equal to 10",
              count));
    }
    try (DbSession session = dbClient.openSession(false)) {
      PropertyDto property =
          dbClient
              .propertiesDao()
              .selectGlobalProperty(session, CommunityClusterConstants.SONAR_CE_WORKER_COUNT);
      if (property == null) {
        property = new PropertyDto().setKey(CommunityClusterConstants.SONAR_CE_WORKER_COUNT);
      }
      property.setValue(String.valueOf(count));
      dbClient.propertiesDao().saveProperty(session, property);
      session.commit();
    }
    response.noContent();
  }
}
