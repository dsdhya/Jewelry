package ru.university.jewelry.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.config.StorageProperties;
import ru.university.jewelry.exception.InvalidFileException;

@Slf4j
@Service
@RequiredArgsConstructor
public class LocalFileStorageService implements StorageService {

    private final StorageProperties storageProperties;
    private final FileSignatureValidator signatureValidator;

    @Override
    public String store(String subDirectory, MultipartFile file) {
        try {
            byte[] content = file.getBytes();
            signatureValidator.assertAllowedImage(content);
            Path targetDir = Path.of(storageProperties.getRootDir(), subDirectory);
            Files.createDirectories(targetDir);

            String extension = content[1] == 0x50 ? ".png" : ".jpg";
            String fileName = UUID.randomUUID() + extension;
            Path targetFile = targetDir.resolve(fileName);
            Files.write(targetFile, content);
            log.info("Сохранён файл {} ({} байт, исходное имя {})", targetFile, content.length,
                    file.getOriginalFilename());
            return "/" + subDirectory + "/" + fileName;
        } catch (IOException e) {
            log.error("Не удалось сохранить файл {}", file.getOriginalFilename(), e);
            throw new InvalidFileException("Не удалось сохранить файл: " + e.getMessage());
        }
    }

    @Override
    public void delete(String relativeUrl) {
        if (relativeUrl == null || relativeUrl.isBlank()) {
            return;
        }
        String clean = relativeUrl.startsWith("/") ? relativeUrl.substring(1) : relativeUrl;
        Path root = Path.of(storageProperties.getRootDir()).toAbsolutePath().normalize();
        Path target = root.resolve(clean).normalize();
        if (!target.startsWith(root)) {
            log.warn("Попытка удалить файл вне каталога хранения: {}", relativeUrl);
            return;
        }
        try {
            if (Files.deleteIfExists(target)) {
                log.info("Удалён файл {}", target);
            }
        } catch (IOException e) {
            log.warn("Не удалось удалить файл {}: {}", target, e.getMessage());
        }
    }
}
