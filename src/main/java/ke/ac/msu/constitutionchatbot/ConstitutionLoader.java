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
        // We save the file to the root directory of the project
        File vectorStoreFile = new File("vector-store.json");

        // 1. If the file exists, load it instantly (Fast startup for Render)
        if (vectorStoreFile.exists()) {
            System.out.println("⚡ Found saved vector store. Loading...");
            SimpleVectorStore simpleStore = (SimpleVectorStore) vectorStore;
            simpleStore.load(vectorStoreFile);
            System.out.println("✅ Vector store loaded from file!");
            return;
        }

        // 2. If not, build it from the PDF (Happens the very first time)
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

        vectorStore.add(chunks);
        System.out.println("✅ Loaded " + chunks.size() + " chunks into the vector store");

        // 3. Save it to disk so we don't have to do this again
        SimpleVectorStore simpleStore = (SimpleVectorStore) vectorStore;
        simpleStore.save(vectorStoreFile);
        System.out.println("💾 Saved vector store to " + vectorStoreFile.getAbsolutePath());
    }
}