package ke.ac.msu.constitutionchatbot;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.List;

@Component
public class ConstitutionLoader implements CommandLineRunner {

    private final VectorStore vectorStore;

    @Value("classpath:data/constitution.pdf")
    private Resource pdfResource;

    public ConstitutionLoader(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @Override
    public void run(String... args) throws Exception {
        File vectorStoreFile = new File("vector-store.json");

        // 1. If the file exists, load it instantly (fast startup on Render)
        if (vectorStoreFile.exists()) {
            System.out.println("⚡ Found saved vector store. Loading...");
            SimpleVectorStore simpleStore = (SimpleVectorStore) vectorStore;
            simpleStore.load(vectorStoreFile);
            System.out.println("✅ Vector store loaded from file!");
            return;
        }

        // 2. Build it from the PDF (first run only)
        System.out.println("📖 Loading Constitution of Kenya...");
        PagePdfDocumentReader reader = new PagePdfDocumentReader(pdfResource);
        List<Document> pages = reader.get();

        TokenTextSplitter splitter = TokenTextSplitter.builder()
                .withChunkSize(800)
                .withMinChunkSizeChars(150)
                .withMinChunkLengthToEmbed(5)
                .withMaxNumChunks(10000)
                .withKeepSeparator(true)
                .build();

        List<Document> chunks = splitter.apply(pages);
        System.out.println("✅ Split into " + chunks.size() + " chunks");

        // 3. Embed in small batches with a delay to respect Gemini free-tier
        //    rate limit (30,000 embedding tokens per minute).
        int batchSize = 10;
        for (int i = 0; i < chunks.size(); i += batchSize) {
            int end = Math.min(i + batchSize, chunks.size());
            List<Document> batch = chunks.subList(i, end);
            vectorStore.add(batch);
            System.out.println("Embedded batch " + ((i / batchSize) + 1)
                    + " (" + batch.size() + " chunks)");

            if (end < chunks.size()) {
                Thread.sleep(5000); // 5s pause between batches
            }
        }

        System.out.println("✅ Loaded " + chunks.size() + " chunks into the vector store");

        // 4. Save to disk so we don't have to embed again
        SimpleVectorStore simpleStore = (SimpleVectorStore) vectorStore;
        simpleStore.save(vectorStoreFile);
        System.out.println("💾 Saved vector store to " + vectorStoreFile.getAbsolutePath());
    }
}