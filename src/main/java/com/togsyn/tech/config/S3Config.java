package com.togsyn.tech.config;

import org.springframework.beans.factory.annotation.Value;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class S3Config {

    @Value("${aws.region}")
    private String region;

    /**
     * DefaultCredentialsProvider automatically discovers credentials in this order:
     * env vars -> Java system properties -> ~/.aws/credentials -> EC2/ECS instance
     * metadata (IAM role). On EC2 with a role attached, it transparently uses that
     * role and rotates temporary credentials automatically — no static keys needed,
     * and nothing to configure differently between local and prod as long as your
     * local machine has its own AWS credentials configured separately (e.g. via
     * `aws configure` or a profile), which DefaultCredentialsProvider also picks up.
     */
    @Bean
    public AwsCredentialsProvider awsCredentialsProvider() {
        return DefaultCredentialsProvider.create();
    }

    @Bean
    public S3Client s3Client(AwsCredentialsProvider awsCredentialsProvider) {
        return S3Client.builder()
                .region(Region.of(region))
                .credentialsProvider(awsCredentialsProvider)
                .build();
    }

    @Bean
    public S3Presigner s3Presigner(AwsCredentialsProvider awsCredentialsProvider) {
        return S3Presigner.builder()
                .region(Region.of(region))
                .credentialsProvider(awsCredentialsProvider)
                .build();
    }
}