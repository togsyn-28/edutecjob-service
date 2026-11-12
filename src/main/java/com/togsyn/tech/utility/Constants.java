package com.togsyn.tech.utility;

public class Constants {

    private Constants() {}

    public static final String ORDER_STATUS_PENDING = "PENDING";
    public static final String ORDER_STATUS_PAYMENT_SUCCESS = "PAYMENT_SUCCESS";
    public static final String ORDER_STATUS_COMPLETED = "COMPLETED";
    public static final String ORDER_STATUS_FAILED = "FAILED";
    public static final String ORDER_STATUS_CREDIT_FAILED = "CREDIT_FAILED";
    public static final String ORDER_STATUS_REFUND_PENDING = "REFUND_PENDING";
    public static final String ORDER_STATUS_REFUNDED = "REFUNDED";
    public static final String ORDER_STATUS_REFUND_FAILED = "REFUND_FAILED";

    public static final String ROLE_TEACHER = "TEACHER";
    public static final String ROLE_STUDENT = "STUDENT";
    public static final String ROLE_JOB_SEEKER = "JOB_SEEKER";
    public static final String ROLE_RECRUITER = "RECRUITER";
    public static final String ROLE_CODE_TEACHER = "role_teacher";
    public static final String ROLE_CODE_STUDENT = "role_student";
    public static final String ROLE_CODE_JOB_SEEKER = "role_job_seeker";
    public static final String ROLE_CODE_RECRUITER = "role_recruiter";
    public static final String ROLE_CODE_ADMIN = "role_admin";

    public static final String NOTIFICATION_FLAG_UNREAD = "N";
    public static final String NOTIFICATION_FLAG_READ = "Y";

    // No leading slash — must match the key format S3Service.uploadProfilePhoto()
    // actually generates ("profile-photos/{userId}/{uuid}.{ext}"). This previously
    // had a leading slash, so the startsWith() check in
    // UserQueryService.mapToUserDTO() never matched — every profile photo fell
    // through to being returned as a raw S3 key instead of a real URL, regardless
    // of whether the S3 bucket itself allowed public read.
    public static final String PROFILE_PHOTO_S3_PREFIX = "profile-photos";

    public static final String CONTACT_UNLOCK_TARGET_TYPE = "CONTACT";
    public static final String TXN_STATUS_SUCCESS = "SUCCESS";

    public static final int MAX_PAGE_SIZE = 100;

}