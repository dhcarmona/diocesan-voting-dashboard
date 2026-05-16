package org.iecr.voting.dto;

public record VoteCountUpdate(Long itemId, int totalVotesCast, int membersPresent) {}
