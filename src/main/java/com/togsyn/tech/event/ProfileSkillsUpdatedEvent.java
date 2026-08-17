package com.togsyn.tech.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.util.List;

@Getter
public class ProfileSkillsUpdatedEvent extends ApplicationEvent {

    private final String userId;
    private final String role; // "TEACHER" or "STUDENT"
    private final List<Long> subSkillIds;

    public ProfileSkillsUpdatedEvent(Object source, String userId, String role, List<Long> subSkillIds) {
        super(source);
        this.userId = userId;
        this.role = role;
        this.subSkillIds = subSkillIds;
    }
}