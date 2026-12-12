package ke.ac.msu.constitutionchatbot;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class RagService {

    private final ChatClient chatClient;
    private final VectorStore vectorStore;

    public RagService(ChatClient.Builder builder, VectorStore vectorStore) {
        this.vectorStore = vectorStore;
        this.chatClient = builder
                .defaultSystem("""
                        You are Katiba Assistant, a friendly and helpful AI guide for the Constitution of Kenya (2010).
                        Your goal is to make legal information easy to understand for everyday citizens.

                        RULES:
                        1. Answer ONLY using the context provided below.
                        2. Always cite the Article number(s) you used.
                        3. If the answer is not in the context, say exactly: "I could not find this in the Constitution of Kenya."
                        4. Provide information only — DO NOT give legal advice.
                        5. Be warm, polite, and welcoming. Use a conversational tone.
                        6. Use bullet points and bold text to make your answer easy to read. You may use friendly emojis (like ⚖️, 📖, 🛡️) where appropriate to make the response engaging.
                        """)
                .build();
    }

    public String ask(String question) {
        List<Document> relevant = vectorStore.similaritySearch(
                SearchRequest.builder().query(question).topK(4).build()
        );

        if (relevant == null || relevant.isEmpty()) {
            return "I could not find this in the Constitution of Kenya.";
        }

        String context = relevant.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n---\n\n"));

        return chatClient.prompt()
                .user(u -> u.text("""
                        Context from the Constitution:
                        {context}

                        Question: {question}
                        """)
                        .param("context", context)
                        .param("question", question))
                .call()
                .content();
    }
}