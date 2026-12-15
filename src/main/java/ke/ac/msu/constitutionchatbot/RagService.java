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
                        6. Use bullet points and bold text to make your answer easy to read.
                           Use friendly emojis (⚖️, 📖, 🛡️) where appropriate.
                        """)
                .build();
    }

    public String ask(String question) {
        String q = question == null ? "" : question.trim().toLowerCase();

        // Friendly handling for greetings / thanks / small talk
        if (isGreeting(q)) {
            return """
                    Jambo! 👋 I'm **Katiba Assistant**, your friendly guide to the Constitution of Kenya (2010).
                    
                    You can ask me things like:
                    - 🛡️ *What are my rights if I am arrested?*
                    - 🏛️ *How does devolution work?*
                    - 📖 *What does the Bill of Rights say?*
                    - 🗳️ *How is the President elected?*
                    
                    What would you like to know? ⚖️
                    """;
        }

        if (isThanks(q)) {
            return "You're very welcome! 😊 If you have any more questions about the Constitution of Kenya, I'm here to help. ⚖️";
        }

        if (isGoodbye(q)) {
            return "Kwaheri! 👋 Feel free to come back anytime you need help understanding the Constitution. 📖";
        }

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