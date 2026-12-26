package com.krikbuzz.live.ai;

public record CommentaryResponse(String type, int seq, String commentary, String source) {
    public CommentaryResponse(String type, int seq, String commentary) {
        this(type, seq, commentary, "AI");
    }
}
