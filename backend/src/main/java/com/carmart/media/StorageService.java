package com.carmart.media;

import com.carmart.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.net.URI;
import java.util.List;

/** Thin wrapper over any S3-compatible store (SeaweedFS locally). */
@Service
public class StorageService {
    public static final String PUBLIC_PREFIX = "/media/";
    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private final S3Client s3;
    private final String bucket;
    private volatile boolean bucketReady;

    public StorageService(AppProperties props) {
        var cfg = props.storage();
        this.bucket = cfg.bucket();
        this.s3 = S3Client.builder()
                .endpointOverride(URI.create(cfg.endpoint()))
                .region(Region.US_EAST_1)
                .forcePathStyle(true)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(cfg.accessKey(), cfg.secretKey())))
                .build();
    }

    public void put(String key, byte[] bytes, String contentType) {
        ensureBucket();
        s3.putObject(b -> b.bucket(bucket).key(key).contentType(contentType).cacheControl("public, max-age=2592000"),
                RequestBody.fromBytes(bytes));
    }

    public void delete(List<String> keys) {
        for (String key : keys) {
            try {
                s3.deleteObject(b -> b.bucket(bucket).key(key));
            } catch (S3Exception e) {
                log.warn("Could not delete object {}: {}", key, e.getMessage());
            }
        }
    }

    public static String publicUrl(String key) {
        return key == null ? null : PUBLIC_PREFIX + key;
    }

    private void ensureBucket() {
        if (bucketReady) return;
        try {
            s3.headBucket(b -> b.bucket(bucket));
        } catch (NoSuchBucketException e) {
            s3.createBucket(b -> b.bucket(bucket));
        } catch (S3Exception e) {
            if (e.statusCode() != 404) throw e;
            s3.createBucket(b -> b.bucket(bucket));
        }
        bucketReady = true;
    }
}
