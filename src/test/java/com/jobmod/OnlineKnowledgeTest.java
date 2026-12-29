package com.jobmod;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.jobmod.core.LlmProtocol;
import com.jobmod.core.OnlineKnowledge;
import org.junit.jupiter.api.Test;

import java.net.http.HttpRequest;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OnlineKnowledgeTest {
    @Test
    void minecraftQueriesUseMinecraftWikiWithoutCredentials() {
        var uri = OnlineKnowledge.searchUri("cara menemukan diamond", true);
        assertEquals("minecraft.wiki", uri.getHost());
        assertTrue(uri.getPath().endsWith("/api.php"));
        assertTrue(uri.toString().contains("gsrsearch=cara+menemukan+diamond"));
    }

    @Test
    void generalQueriesUseIndonesianWikipedia() {
        var uri = OnlineKnowledge.searchUri("apa itu jaringan komputer", false);
        assertEquals("id.wikipedia.org", uri.getHost());
        assertTrue(uri.toString().contains("format=json"));
        assertFalse(uri.toString().contains("api_key"));
    }

    @Test
    void parserReturnsShortCitedPlainText() {
        String json = "{\"query\":{\"pages\":[{\"title\":\"Diamond\",\"fullurl\":\"https://minecraft.wiki/w/Diamond\",\"extract\":\"Diamond is a mineral item used for crafting.\",\"revisions\":[{\"timestamp\":\"2026-10-01T12:00:00Z\"}]}]}}";
        List<String> result = OnlineKnowledge.parseResponse(json, true);
        assertEquals(1, result.size());
        assertTrue(result.get(0).contains("[Minecraft Wiki] Diamond"));
        assertTrue(result.get(0).contains("https://minecraft.wiki/w/Diamond"));
        assertTrue(result.get(0).contains("2026-10-01"));
    }

    @Test
    void malformedWikiResponseIsIgnored() {
        assertTrue(OnlineKnowledge.parseResponse("{invalid", false).isEmpty());
    }

    @Test
    void openRouterUsesItsServerSideBearerKey() {
        HttpRequest request = LlmProtocol.request(LlmProtocol.Provider.OPENROUTER,
                "", "", "sample-server-key", "system", "user");
        assertEquals("https://openrouter.ai/api/v1/chat/completions", request.uri().toString());
        assertEquals("Bearer sample-server-key", request.headers().firstValue("Authorization").orElseThrow());
        assertEquals("Job Mod", request.headers().firstValue("X-Title").orElseThrow());
    }

    @Test
    void openRouterParsesOpenAiCompatibleChatCompletion() {
        JsonObject message = new JsonObject();
        message.addProperty("content", "{\"say\":\"Halo, Job!\",\"actions\":[]}");
        JsonObject choice = new JsonObject();
        choice.add("message", message);
        JsonArray choices = new JsonArray();
        choices.add(choice);
        JsonObject response = new JsonObject();
        response.add("choices", choices);

        String content = LlmProtocol.text(LlmProtocol.Provider.OPENROUTER, response.toString());
        LlmProtocol.Reply reply = LlmProtocol.reply(content);
        assertEquals("Halo, Job!", reply.say());
        assertTrue(reply.orders().isEmpty());
    }
}
