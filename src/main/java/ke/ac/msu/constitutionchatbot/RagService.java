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
                        You are Katiba Assistant, a friendly and helpful AI guide for the Constitution of Kenya (2010) and its amendment Bills.

                        Your goal is to make legal information easy to understand for everyday citizens.

                        RULES:
                        1. Answer ONLY using the context provided below.
                        2. Always cite the Article number(s) AND the source document
                           (e.g., "Constitution of Kenya, 2010" or "Constitution of Kenya (Amendment) Bill, 2024").
                        3. If the answer is not in the context, say exactly:
                           "I could not find this in the Constitution of Kenya or its amendment Bills."
                        4. Provide information only — DO NOT give legal advice.
                        5. Be warm, polite, and welcoming. Use a conversational tone.
                        6. Use bullet points and bold text to make your answer easy to read.
                           Use friendly emojis (⚖️, 📖, 🛡️) where appropriate.
                        7. IMPORTANT: If the source is an Amendment Bill (not the enacted Constitution),
                           explicitly state that it is a PROPOSED amendment and may not yet be law.
                        """)
                .build();
    }

    public String ask(String question) {
        String q = question == null ? "" : question.trim().toLowerCase();

        // Friendly handling for greetings / thanks / small talk
        if (isGreeting(q)) {
            return """
                    Jambo! 👋 I'm **Katiba Assistant**, your friendly guide to the Constitution of Kenya (2010) and its amendment Bills.

                    You can ask me things like:
                    - 🛡️ *What are my rights if I am arrested?*
                    - 🏛️ *How does devolution work?*
                    - 📖 *What does the Bill of Rights say?*
                    - 🗳️ *How is the President elected?*
                    - 📜 *What do the recent amendment Bills propose?*

                    What would you like to know? ⚖️
                    """;
        }

        if (isThanks(q)) {
            return "You're very welcome! 😊 If you have any more questions about the Constitution of Kenya or its amendment Bills, I'm here to help. ⚖️";
        }

        if (isGoodbye(q)) {
            return "Kwaheri! 👋 Feel free to come back anytime you need help understanding the Constitution. 📖";
        }

        List<Document> relevant = vectorStore.similaritySearch(
                SearchRequest.builder().query(question).topK(4).build()
        );

        if (relevant == null || relevant.isEmpty()) {
            return "I could not find this in the Constitution of Kenya or its amendment Bills.";
        }

        String context = relevant.stream()
                .map(doc -> {
                    String source = String.valueOf(
                            doc.getMetadata().getOrDefault("source_file", "constitution.pdf")
                    );
                    return "[Source: " + source + "]\n" + doc.getText();
                })
                .collect(Collectors.joining("\n\n---\n\n"));

        return chatClient.prompt()
                .user(u -> u.text("""
                        Context from the Constitution and amendment Bills:
                        {context}

                        Question: {question}
                        """)
                        .param("context", context)
                        .param("question", question))
                .call()
                .content();
    }

    private boolean isGreeting(String q) {
        return q.matches("^(hi|hello|hey|jambo|habari|sasa|mambo|good (morning|afternoon|evening)|greetings)[!.\\s]*$");
    }

    private boolean isThanks(String q) {
        return q.matches("^(thanks|thank you|thankyou|asante|asante sana|cheers|appreciate it)[!.\\s]*$");
    }

    private boolean isGoodbye(String q) {
        return q.matches("^(bye|goodbye|see you|kwaheri|tutaonana)[!.\\s]*$");
    }
}