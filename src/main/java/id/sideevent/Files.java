package id.sideevent;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import org.bukkit.configuration.file.YamlConfiguration;

final class Files {
  static void write(File file, YamlConfiguration yaml) throws IOException {
    Path target = file.toPath();
    java.nio.file.Files.createDirectories(target.getParent());
    Path tmp = java.nio.file.Files.createTempFile(target.getParent(), "sideevent-", ".tmp");
    try {
      java.nio.file.Files.writeString(tmp, yaml.saveToString(), StandardCharsets.UTF_8);
      try (FileChannel channel = FileChannel.open(tmp, StandardOpenOption.WRITE)) {
        channel.force(true);
      }
      java.nio.file.Files.move(
          tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    } finally {
      java.nio.file.Files.deleteIfExists(tmp);
    }
  }

  static YamlConfiguration read(File file) throws IOException {
    YamlConfiguration y = new YamlConfiguration();
    if (file.exists())
      try {
        y.load(file);
      } catch (org.bukkit.configuration.InvalidConfigurationException e) {
        throw new IOException("Invalid YAML: " + file, e);
      }
    return y;
  }
}
