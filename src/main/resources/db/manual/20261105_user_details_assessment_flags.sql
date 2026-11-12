-- Manual-only artifact. Run with psql -v ON_ERROR_STOP=1.
BEGIN;

SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '30s';

LOCK TABLE public.user_details IN ACCESS EXCLUSIVE MODE;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM public.user_details
        WHERE free_assessment_used IS NULL
           OR free_medium_assessment_used IS NULL
           OR free_high_assessment_used IS NULL
    ) THEN
        RAISE EXCEPTION USING
            ERRCODE = '23502',
            MESSAGE =
                'Assessment flag NULL records require explicit reconciliation; no changes applied';
    END IF;
END
$$;

ALTER TABLE public.user_details
    ALTER COLUMN free_assessment_used SET DEFAULT false,
    ALTER COLUMN free_medium_assessment_used SET DEFAULT false,
    ALTER COLUMN free_high_assessment_used SET DEFAULT false,
    ALTER COLUMN free_assessment_used SET NOT NULL,
    ALTER COLUMN free_medium_assessment_used SET NOT NULL,
    ALTER COLUMN free_high_assessment_used SET NOT NULL;

COMMIT;
