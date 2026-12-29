package com.aura.app;

import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import java.io.File;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.*;
import java.util.regex.*;

/** The on-device model. Only used from the chat's single background thread. */
final class Ai {
    static final class Answer {
        final String text, thought;
        Answer(String text, String thought) { this.text = text; this.thought = thought; }
    }

    private static Engine engine;
    private static boolean seeing;
    private static String loadedPath;

    private static void load(File model, boolean vision) throws Exception {
        if (engine != null && seeing == vision && model.getAbsolutePath().equals(loadedPath)) return;
        if (engine != null) { engine.close(); engine = null; }
        Engine e = new Engine(new EngineConfig(model.getAbsolutePath(), new Backend.CPU(),
                vision ? new Backend.CPU() : null, null, null, null, null));
        e.initialize();
        engine = e;
        seeing = vision;
        loadedPath = model.getAbsolutePath();
    }

    /** image may be null. */
    static Answer ask(File model, String prompt, File image, boolean think) throws Exception {
        if (model.getName().endsWith(".gguf")) {
            if (image == null) {
                if (engine != null) { engine.close(); engine = null; } // free memory first
                String out = LlamaBridge.ask(model.getAbsolutePath(), prompt);
                int end = out.lastIndexOf("</think>");
                if (end < 0) return split(out, "");
                return new Answer(out.substring(end + 8).trim(), out.substring(0, end).replace("<think>", "").trim());
            }
            model = new File(model.getParentFile(), Chat.FILE);
            if (!model.exists()) throw new Exception("Photos need the Pro model. Download it in Settings.");
        }
        if (image != null && !model.getName().equals(Chat.FILE)) {
            model = new File(model.getParentFile(), Chat.FILE);
            if (!model.exists()) throw new Exception("Photos need the Pro model. Download it in Settings.");
        }
        LlamaBridge.release();
        load(model, image != null);
        Map<String, Object> extra = new HashMap<>();
        extra.put("enable_thinking", think);
        // a new conversation each time keeps memory use small
        try (Conversation talk = engine.createConversation(new ConversationConfig())) {
            Object reply = image == null ? talk.sendMessage(prompt, extra) : sendImage(talk, prompt, image, extra);
            return split(reply.toString(), thought(reply));
        }
    }

    /** Called by reflection so that a different library version cannot break the build. */
    private static Object sendImage(Conversation talk, String prompt, File image, Map<String, Object> extra) throws Exception {
        String p = "com.google.ai.edge.litertlm.";
        Class<?> content = Class.forName(p + "Content"), contents = Class.forName(p + "Contents");
        Object parts = Array.newInstance(content, 2);
        Array.set(parts, 0, Class.forName(p + "Content$ImageFile").getConstructor(String.class).newInstance(image.getAbsolutePath()));
        Array.set(parts, 1, Class.forName(p + "Content$Text").getConstructor(String.class).newInstance(prompt));
        Object companion = contents.getField("Companion").get(null);
        Object message = companion.getClass().getMethod("of", parts.getClass()).invoke(companion, parts);
        Method send = talk.getClass().getMethod("sendMessage", contents, Map.class);
        return send.invoke(talk, message, extra);
    }

    private static String thought(Object reply) {
        try {
            Object channels = reply.getClass().getMethod("getChannels").invoke(reply);
            Object t = ((Map<?, ?>) channels).get("thought");
            return t == null ? "" : t.toString().trim();
        } catch (ReflectiveOperationException | ClassCastException e) {
            return "";
        }
    }

    private static final Pattern INLINE = Pattern.compile("(?s)<\\|channel>thought(.*?)<channel\\|>|<think>(.*?)</think>");

    /** Moves any reasoning written inside the answer out of it. */
    static Answer split(String text, String thought) {
        Matcher m = INLINE.matcher(text);
        StringBuilder found = new StringBuilder(thought);
        while (m.find()) {
            String t = m.group(1) != null ? m.group(1) : m.group(2);
            if (thought.isEmpty()) found.append(t);
        }
        return new Answer(INLINE.matcher(text).replaceAll("").trim(), found.toString().trim());
    }
}
