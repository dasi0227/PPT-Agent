package com.dasi.ppt.agent.domain.shared.event;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class Event<T> {

    private String name;
    private T data;
}
