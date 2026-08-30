package com.example.financeagent.application;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class ToolRegistry {
    private final Map<String, AgentTool<?, ?>> tools = new HashMap<>();

    public void register(AgentTool<?, ?> tool) {
        Objects.requireNonNull(tool, "tool");
        if (tool.name() == null || tool.name().isBlank()) {
            throw new IllegalArgumentException("工具名称不能为空");
        }
        if (tools.putIfAbsent(tool.name(), tool) != null) {
            throw new IllegalArgumentException("工具名称重复：" + tool.name());
        }
    }

    @SuppressWarnings("unchecked")
    public <I, O> O execute(String name, I input) {
        AgentTool<I, O> tool = (AgentTool<I, O>) tools.get(name);
        if (tool == null) {
            throw new IllegalArgumentException("未注册工具：" + name);
        }
        return tool.execute(input);
    }
}
