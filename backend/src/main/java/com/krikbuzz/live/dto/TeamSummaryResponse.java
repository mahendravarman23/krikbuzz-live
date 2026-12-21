package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.Team;

import java.util.UUID;

public record TeamSummaryResponse(
        UUID id,
        String name,
        String shortName
) {
    public static TeamSummaryResponse from(Team team) {
        return new TeamSummaryResponse(team.getId(), team.getName(), team.getShortName());
    }
}
