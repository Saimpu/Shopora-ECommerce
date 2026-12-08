package com.thecodereveal.shopease.controllers;

import com.thecodereveal.shopease.services.FileUploadService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/file")
@CrossOrigin
public class FileUpload {

    @Autowired
    private FileUploadService fileUploadService;

    @PostMapping
    public ResponseEntity<?> fileUpload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("fileName") String fileName) {

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", "File is empty")
            );
        }

        try {

            String imageUrl = fileUploadService.uploadFile(
                    file, fileName
            );

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of(
                            "message", "File uploaded successfully",
                            "imageUrl", imageUrl
                    ));

        } catch (Exception e) {

            return ResponseEntity.status(
                    HttpStatus.INTERNAL_SERVER_ERROR
            ).body(Map.of(
                    "message", "File upload failed"
            ));
        }
    }
}