package com.example.financeagent.application;

public interface AgentTool<I, O> {
    String name();

    O execute(I input);
}
