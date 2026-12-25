package com.krikbuzz.live.ai;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class AskMatchController {

    private final AskMatchService askMatchService;

    public AskMatchController(AskMatchService askMatchService) {
        this.askMatchService = askMatchService;
    }

    @PostMapping("/{id}/ask")
    public AskMatchResponse ask(
            @PathVariable String id,
            @Valid @RequestBody AskMatchRequest request
    ) {
        return askMatchService.ask(id, request);
    }
}
