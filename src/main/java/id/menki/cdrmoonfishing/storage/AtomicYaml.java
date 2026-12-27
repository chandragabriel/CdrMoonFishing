package id.menki.cdrmoonfishing.storage;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public final class AtomicYaml {
    private AtomicYaml() {}

    // Never turn a parse/read failure into an empty, writable account.
    public static YamlConfiguration read(File file) {
        YamlConfiguration yaml = new YamlConfiguration();
        if (Files.notExists(file.toPath())) return yaml;
        try {
            yaml.load(file);
            return yaml;
        } catch (IOException | InvalidConfigurationException ex) {
            throw new IllegalStateException("Cannot load " + file, ex);
        }
    }

    public static void write(File file, String snapshot) throws IOException {
        Path target = file.toPath().toAbsolutePath();
        Path temp = Files.createTempFile(target.getParent(), ".cmf-", ".tmp");
        try {
            try (FileChannel out = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                ByteBuffer bytes = StandardCharsets.UTF_8.encode(snapshot);
                while (bytes.hasRemaining()) out.write(bytes);
                out.force(true);
            }
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
