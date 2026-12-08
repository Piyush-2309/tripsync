
package com.tripsync.document.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DocumentStorageService {

    private final S3Client s3Client;

    @Value("${app.storage.bucket}")
    private String bucket;

    public String store(MultipartFile file) {

        String originalName = file.getOriginalFilename();
        String extension = "";

        if (originalName != null) {
            int dotIndex = originalName.lastIndexOf('.');

            if (dotIndex >= 0) {
                extension = originalName.substring(dotIndex)
                        .replaceAll("[^A-Za-z0-9.]", "");
            }
        }

        // Generate a unique key so files never overwrite one another.
        String storageKey = UUID.randomUUID() + extension;

        try {
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(storageKey)
                    .contentType(file.getContentType())
                    .contentLength(file.getSize())
                    .build();

            s3Client.putObject(
                    request,
                    RequestBody.fromInputStream(
                            file.getInputStream(),
                            file.getSize()
                    )
            );

            return storageKey;

        } catch (IOException | S3Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to store the uploaded file"
            );
        }
    }

    public Resource load(String storageKey) {

        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(storageKey)
                    .build();

            ResponseInputStream<GetObjectResponse> inputStream =
                    s3Client.getObject(request);

            return new InputStreamResource(inputStream);

        } catch (NoSuchKeyException exception) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Stored document file not found"
            );
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Stored document file not found"
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve the stored file"
            );
        }
    }

    public void delete(String storageKey) {

        try {
            DeleteObjectRequest request = DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(storageKey)
                    .build();

            s3Client.deleteObject(request);

        } catch (S3Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to delete the stored file"
            );
        }
    }
}
