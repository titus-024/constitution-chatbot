package ke.ac.msu.constitutionchatbot;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

@Component
public class ConstitutionLoader implements CommandLineRunner {

    private final VectorStore vectorStore;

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

        // 2. Build from all PDFs in src/main/resources/data/
        System.out.println("📖 Loading Constitution and amendment documents...");
        List<Document> allPages = new ArrayList<>();

        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:data/*.pdf");

        for (Resource pdf : resources) {
            String filename = pdf.getFilename();
            System.out.println("  → Reading: " + filename);

            PagePdfDocumentReader reader = new PagePdfDocumentReader(pdf);
            List<Document> pages = reader.get();

            // Tag each page with its source file name so the LLM can cite it
            for (Document page : pages) {
                page.getMetadata().put("source_file", filename);
            }
            allPages.addAll(pages);
        }

        System.out.println("✅ Total pages loaded: " + allPages.size());

        TokenTextSplitter splitter = TokenTextSplitter.builder()
                .withChunkSize(800)
                .withMinChunkSizeChars(150)
                .withMinChunkLengthToEmbed(5)
                .withMaxNumChunks(10000)
                .withKeepSeparator(true)
                .build();

        List<Document> chunks = splitter.apply(allPages);
        System.out.println("✅ Split into " + chunks.size() + " chunks");

        // 3. Embed in batches with delay to respect Gemini free-tier limits
        int batchSize = 10;
        for (int i = 0; i < chunks.size(); i += batchSize) {
            int end = Math.min(i + batchSize, chunks.size());
            List<Document> batch = chunks.subList(i, end);
            vectorStore.add(batch);
            System.out.println("Embedded batch " + ((i / batchSize) + 1)
                    + " (" + batch.size() + " chunks)");

            if (end < chunks.size()) {
                Thread.sleep(5000);
            }
        }

        System.out.println("✅ Loaded " + chunks.size() + " chunks into the vector store");

        // 4. Save to disk so next startup is instant
        SimpleVectorStore simpleStore = (SimpleVectorStore) vectorStore;
        simpleStore.save(vectorStoreFile);
        System.out.println("💾 Saved vector store to " + vectorStoreFile.getAbsolutePath());
    }
}