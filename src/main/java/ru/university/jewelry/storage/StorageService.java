package ru.university.jewelry.storage;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    String store(String subDirectory, MultipartFile file);

    void delete(String relativeUrl);
}
