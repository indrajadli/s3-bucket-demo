package org.example;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.util.Map;

public class S3FileUploadHandler implements RequestHandler<Map<String, String>, String> {

    private static final S3Client s3Client = S3Client.builder()
            .region(Region.AP_SOUTH_1)
            .build();

    private static final String BUCKET_NAME = System.getenv("S3_BUCKET_NAME");

    @Override
    public String handleRequest(Map<String, String> event, Context context) {
        try {

            String content = (event != null && event.containsKey("content"))
                    ? event.get("content")
                    : "Hello S3! This is a simple text file uploaded via Java Lambda. 🚀";

            String filename = (event != null && event.containsKey("filename"))
                    ? event.get("filename")
                    : "my-simple-file.txt";

            context.getLogger().log("Target Bucket: " + BUCKET_NAME);
            context.getLogger().log("Uploading content to: " + filename);

            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(BUCKET_NAME)
                            .key(filename)
                            .contentType("text/plain")
                            .build(),
                    RequestBody.fromString(content));

            return "Success! File '" + filename + "' uploaded to bucket '" + BUCKET_NAME + "'.";

        } catch (Exception e) {
            context.getLogger().log("ERROR: " + e.getMessage());
            return "Upload failed: " + e.getMessage();
        }
    }
}
