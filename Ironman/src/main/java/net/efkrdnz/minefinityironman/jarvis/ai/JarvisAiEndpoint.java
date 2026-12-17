package net.efkrdnz.minefinityironman.jarvis.ai;

import java.util.List;

public interface JarvisAiEndpoint {
    String transcribe(short[] var1, int var2) throws JarvisAiException;

    String chat(List<JarvisChatMessage> var1) throws JarvisAiException;

    JarvisSynthesizedAudio synthesize(String var1) throws JarvisAiException;

    default List<String> listModels() throws JarvisAiException {
        return List.of();
    }
}
