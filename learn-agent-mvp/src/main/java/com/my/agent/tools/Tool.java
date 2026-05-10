package com.my.agent.tools;

import java.util.Map;

public interface Tool {

    String getName();

    String getDescription();

    Map<String, Object> getSchema();

    String execute(Map<String, Object> args);
}
