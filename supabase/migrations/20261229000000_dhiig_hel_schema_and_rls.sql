-- =============================================================================
-- DHIIG HEL — Complete Supabase PostgreSQL Schema & Row Level Security (RLS)
-- Migration: 20261229000000_dhiig_hel_schema_and_rls.sql
--
-- Design Principles:
--   1. All 19 normalized tables with FKs, checks, unique constraints & indexes.
--   2. RLS enabled on EVERY table in public schema (deny-by-default).
--   3. Users can only read/modify their own data; admins have full oversight.
--   4. Zero privilege escalation: SECURITY DEFINER triggers lock immutable /
--      privileged columns (roles, verification status, account status, etc.).
--   5. Zero RLS recursion: helper functions use SECURITY DEFINER + fixed
--      search_path = public, pg_temp.
--   6. Performance: auth.uid() wrapped in (SELECT auth.uid()) for initPlan.
--   7. Privacy: sensitive donor contact info stays private; discovery uses a
--      filtered RPC returning non-sensitive fields only.
--   8. Immutable audit_logs: append-only via triggers / service_role.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- -----------------------------------------------------------------------------
-- 1. ENUM TYPES
-- -----------------------------------------------------------------------------
DO $$ BEGIN
    CREATE TYPE public.app_role AS ENUM ('donor', 'patient', 'hospital', 'admin');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.admin_level AS ENUM ('moderator', 'operations', 'super_admin');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.account_status AS ENUM ('active', 'pending', 'suspended', 'deletion_requested');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.availability_status AS ENUM ('available', 'busy', 'temporarily_unavailable', 'ineligible');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.verification_status AS ENUM ('pending', 'under_review', 'verified', 'rejected', 'suspended');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.urgency_level AS ENUM ('critical', 'urgent', 'normal');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.request_status AS ENUM (
        'submitted',
        'under_review',
        'approved',
        'matching_donors_notified',
        'donor_responded',
        'fulfilled',
        'cancelled',
        'rejected'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.donor_response_status AS ENUM ('notified', 'accepted', 'declined', 'completed', 'no_response');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.notification_channel AS ENUM ('in_app', 'push', 'sms');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.notification_type AS ENUM (
        'emergency_request',
        'matching_blood_alert',
        'donor_response',
        'request_approved',
        'request_rejected',
        'request_status_update',
        'hospital_verification',
        'security_alert'
    );
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
    CREATE TYPE public.report_status AS ENUM ('open', 'investigating', 'resolved', 'dismissed');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

-- -----------------------------------------------------------------------------
-- 2. UTILITY TRIGGER: updated_at
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.set_updated_at()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

-- -----------------------------------------------------------------------------
-- 3. REFERENCE & GEOGRAPHICAL TABLES (Country -> Region -> City -> District)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.blood_groups (
    code text PRIMARY KEY CHECK (code IN ('A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-')),
    display_name_so text NOT NULL,
    display_name_en text NOT NULL,
    can_donate_to text[] NOT NULL DEFAULT '{}',
    can_receive_from text[] NOT NULL DEFAULT '{}',
    sort_order smallint NOT NULL DEFAULT 0,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.countries (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code text NOT NULL UNIQUE CHECK (char_length(code) BETWEEN 2 AND 10),
    name_so text NOT NULL,
    name_en text NOT NULL,
    phone_prefix text NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.regions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    country_id uuid NOT NULL REFERENCES public.countries(id) ON DELETE RESTRICT,
    name_so text NOT NULL,
    name_en text NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (country_id, name_en)
);

CREATE TABLE IF NOT EXISTS public.cities (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    region_id uuid NOT NULL REFERENCES public.regions(id) ON DELETE RESTRICT,
    name_so text NOT NULL,
    name_en text NOT NULL,
    latitude double precision CHECK (latitude BETWEEN -90 AND 90),
    longitude double precision CHECK (longitude BETWEEN -180 AND 180),
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (region_id, name_en)
);

CREATE TABLE IF NOT EXISTS public.districts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    city_id uuid NOT NULL REFERENCES public.cities(id) ON DELETE RESTRICT,
    name_so text NOT NULL,
    name_en text NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (city_id, name_en)
);

-- -----------------------------------------------------------------------------
-- 4. IDENTITY, ROLES & ADMIN TABLES
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.users (
    id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    full_name text NOT NULL CHECK (char_length(trim(full_name)) BETWEEN 2 AND 120),
    phone_number text UNIQUE,
    email text UNIQUE,
    preferred_language text NOT NULL DEFAULT 'so' CHECK (preferred_language IN ('so', 'en')),
    country_id uuid REFERENCES public.countries(id) ON DELETE SET NULL,
    region_id uuid REFERENCES public.regions(id) ON DELETE SET NULL,
    city_id uuid REFERENCES public.cities(id) ON DELETE SET NULL,
    district_id uuid REFERENCES public.districts(id) ON DELETE SET NULL,
    avatar_url text,
    phone_verified boolean NOT NULL DEFAULT false,
    email_verified boolean NOT NULL DEFAULT false,
    account_status public.account_status NOT NULL DEFAULT 'active',
    privacy_show_display_name boolean NOT NULL DEFAULT true,
    deletion_requested_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.user_roles (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    role public.app_role NOT NULL,
    assigned_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, role)
);

CREATE TABLE IF NOT EXISTS public.admin_users (
    user_id uuid PRIMARY KEY REFERENCES public.users(id) ON DELETE CASCADE,
    admin_level public.admin_level NOT NULL DEFAULT 'moderator',
    is_active boolean NOT NULL DEFAULT true,
    mfa_required boolean NOT NULL DEFAULT true,
    granted_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    granted_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- 5. CORE DOMAIN TABLES
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.donor_profiles (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL UNIQUE REFERENCES public.users(id) ON DELETE CASCADE,
    display_name text NOT NULL CHECK (char_length(trim(display_name)) BETWEEN 2 AND 100),
    blood_group_code text NOT NULL REFERENCES public.blood_groups(code) ON DELETE RESTRICT,
    phone_number text,
    email text,
    country_id uuid NOT NULL REFERENCES public.countries(id) ON DELETE RESTRICT,
    region_id uuid NOT NULL REFERENCES public.regions(id) ON DELETE RESTRICT,
    city_id uuid NOT NULL REFERENCES public.cities(id) ON DELETE RESTRICT,
    district_id uuid REFERENCES public.districts(id) ON DELETE SET NULL,
    age_years smallint CHECK (age_years IS NULL OR age_years BETWEEN 16 AND 75),
    eligibility_notes text,
    last_donation_date date,
    availability_status public.availability_status NOT NULL DEFAULT 'available',
    consent_to_receive_requests boolean NOT NULL DEFAULT false,
    consent_updated_at timestamptz,
    share_contact_after_acceptance boolean NOT NULL DEFAULT false,
    profile_image_url text,
    is_verified boolean NOT NULL DEFAULT false,
    verified_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    verified_at timestamptz,
    total_donations integer NOT NULL DEFAULT 0 CHECK (total_donations >= 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.hospitals (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_user_id uuid NOT NULL REFERENCES public.users(id) ON DELETE RESTRICT,
    name text NOT NULL CHECK (char_length(trim(name)) BETWEEN 2 AND 160),
    registration_number text UNIQUE,
    contact_person text NOT NULL,
    phone_number text NOT NULL,
    email text,
    country_id uuid NOT NULL REFERENCES public.countries(id) ON DELETE RESTRICT,
    region_id uuid NOT NULL REFERENCES public.regions(id) ON DELETE RESTRICT,
    city_id uuid NOT NULL REFERENCES public.cities(id) ON DELETE RESTRICT,
    district_id uuid REFERENCES public.districts(id) ON DELETE SET NULL,
    address text NOT NULL,
    latitude double precision CHECK (latitude BETWEEN -90 AND 90),
    longitude double precision CHECK (longitude BETWEEN -180 AND 180),
    logo_url text,
    verification_status public.verification_status NOT NULL DEFAULT 'pending',
    verified_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    verified_at timestamptz,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.hospital_verifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    hospital_id uuid NOT NULL REFERENCES public.hospitals(id) ON DELETE CASCADE,
    submitted_by uuid NOT NULL REFERENCES public.users(id) ON DELETE RESTRICT,
    license_reference text,
    document_storage_path text,
    status public.verification_status NOT NULL DEFAULT 'pending',
    review_notes text,
    reviewed_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    reviewed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.blood_requests (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    requester_user_id uuid NOT NULL REFERENCES public.users(id) ON DELETE RESTRICT,
    hospital_id uuid REFERENCES public.hospitals(id) ON DELETE SET NULL,
    patient_display_name text NOT NULL CHECK (char_length(trim(patient_display_name)) BETWEEN 2 AND 120),
    blood_group_code text NOT NULL REFERENCES public.blood_groups(code) ON DELETE RESTRICT,
    units_required smallint NOT NULL DEFAULT 1 CHECK (units_required BETWEEN 1 AND 20),
    facility_name text NOT NULL CHECK (char_length(trim(facility_name)) BETWEEN 2 AND 160),
    country_id uuid NOT NULL REFERENCES public.countries(id) ON DELETE RESTRICT,
    region_id uuid NOT NULL REFERENCES public.regions(id) ON DELETE RESTRICT,
    city_id uuid NOT NULL REFERENCES public.cities(id) ON DELETE RESTRICT,
    district_id uuid REFERENCES public.districts(id) ON DELETE SET NULL,
    contact_phone text NOT NULL,
    urgency_level public.urgency_level NOT NULL DEFAULT 'urgent',
    required_date date NOT NULL,
    additional_info text CHECK (additional_info IS NULL OR char_length(additional_info) <= 2000),
    status public.request_status NOT NULL DEFAULT 'submitted',
    review_notes text,
    reviewed_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    reviewed_at timestamptz,
    fulfilled_at timestamptz,
    cancelled_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.donor_responses (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id uuid NOT NULL REFERENCES public.blood_requests(id) ON DELETE CASCADE,
    donor_user_id uuid NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    donor_profile_id uuid NOT NULL REFERENCES public.donor_profiles(id) ON DELETE CASCADE,
    response_status public.donor_response_status NOT NULL DEFAULT 'notified',
    message text CHECK (message IS NULL OR char_length(message) <= 500),
    consent_share_contact boolean NOT NULL DEFAULT false,
    responded_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (request_id, donor_user_id)
);

CREATE TABLE IF NOT EXISTS public.donation_history (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    donor_user_id uuid NOT NULL REFERENCES public.users(id) ON DELETE RESTRICT,
    donor_profile_id uuid NOT NULL REFERENCES public.donor_profiles(id) ON DELETE RESTRICT,
    request_id uuid REFERENCES public.blood_requests(id) ON DELETE SET NULL,
    hospital_id uuid REFERENCES public.hospitals(id) ON DELETE SET NULL,
    blood_group_code text NOT NULL REFERENCES public.blood_groups(code) ON DELETE RESTRICT,
    donation_date date NOT NULL,
    units_donated numeric(4,2) NOT NULL DEFAULT 1.00 CHECK (units_donated > 0 AND units_donated <= 5),
    verified_by_hospital boolean NOT NULL DEFAULT false,
    notes text CHECK (notes IS NULL OR char_length(notes) <= 1000),
    created_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- 6. NOTIFICATIONS, REPORTS, AUDIT LOGS & SETTINGS
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES public.users(id) ON DELETE CASCADE,
    type public.notification_type NOT NULL,
    channel public.notification_channel NOT NULL DEFAULT 'in_app',
    title_so text NOT NULL,
    title_en text NOT NULL,
    body_so text NOT NULL,
    body_en text NOT NULL,
    related_entity_type text,
    related_entity_id uuid,
    dedupe_key text,
    is_read boolean NOT NULL DEFAULT false,
    read_at timestamptz,
    delivery_status text NOT NULL DEFAULT 'pending' CHECK (delivery_status IN ('pending', 'sent', 'delivered', 'failed')),
    sent_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, dedupe_key)
);

CREATE TABLE IF NOT EXISTS public.notification_preferences (
    user_id uuid PRIMARY KEY REFERENCES public.users(id) ON DELETE CASCADE,
    emergency_alerts_enabled boolean NOT NULL DEFAULT true,
    matching_request_alerts_enabled boolean NOT NULL DEFAULT true,
    status_updates_enabled boolean NOT NULL DEFAULT true,
    security_alerts_enabled boolean NOT NULL DEFAULT true,
    push_enabled boolean NOT NULL DEFAULT true,
    in_app_enabled boolean NOT NULL DEFAULT true,
    sms_enabled boolean NOT NULL DEFAULT false,
    quiet_hours_start time,
    quiet_hours_end time,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.reports (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_user_id uuid NOT NULL REFERENCES public.users(id) ON DELETE RESTRICT,
    target_entity_type text NOT NULL CHECK (target_entity_type IN ('user', 'donor_profile', 'hospital', 'blood_request')),
    target_entity_id uuid NOT NULL,
    reason_category text NOT NULL CHECK (char_length(trim(reason_category)) BETWEEN 2 AND 80),
    description text NOT NULL CHECK (char_length(trim(description)) BETWEEN 5 AND 2000),
    status public.report_status NOT NULL DEFAULT 'open',
    admin_notes text,
    resolved_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    resolved_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.audit_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_user_id uuid REFERENCES public.users(id) ON DELETE SET NULL,
    actor_role text,
    action text NOT NULL,
    entity_type text NOT NULL,
    entity_id uuid,
    old_values jsonb,
    new_values jsonb,
    ip_address inet,
    user_agent text,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS public.application_settings (
    key text PRIMARY KEY CHECK (char_length(trim(key)) BETWEEN 2 AND 100),
    value jsonb NOT NULL,
    description text,
    is_public boolean NOT NULL DEFAULT false,
    updated_by uuid REFERENCES public.users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

-- -----------------------------------------------------------------------------
-- 7. INDEXES (Foreign Keys + RLS & Search Filters)
-- -----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_regions_country ON public.regions(country_id);
CREATE INDEX IF NOT EXISTS idx_cities_region ON public.cities(region_id);
CREATE INDEX IF NOT EXISTS idx_districts_city ON public.districts(city_id);

CREATE INDEX IF NOT EXISTS idx_users_status ON public.users(account_status);
CREATE INDEX IF NOT EXISTS idx_users_location ON public.users(country_id, region_id, city_id);
CREATE INDEX IF NOT EXISTS idx_user_roles_user ON public.user_roles(user_id);
CREATE INDEX IF NOT EXISTS idx_user_roles_role ON public.user_roles(role);
CREATE INDEX IF NOT EXISTS idx_admin_users_active ON public.admin_users(is_active) WHERE is_active = true;

CREATE INDEX IF NOT EXISTS idx_donor_profiles_search
    ON public.donor_profiles(blood_group_code, country_id, region_id, city_id, availability_status, is_verified)
    WHERE consent_to_receive_requests = true;
CREATE INDEX IF NOT EXISTS idx_donor_profiles_district ON public.donor_profiles(district_id);

CREATE INDEX IF NOT EXISTS idx_hospitals_owner ON public.hospitals(owner_user_id);
CREATE INDEX IF NOT EXISTS idx_hospitals_directory
    ON public.hospitals(country_id, region_id, city_id, verification_status, is_active);
CREATE INDEX IF NOT EXISTS idx_hospital_verifications_hospital ON public.hospital_verifications(hospital_id, status);

CREATE INDEX IF NOT EXISTS idx_blood_requests_requester ON public.blood_requests(requester_user_id);
CREATE INDEX IF NOT EXISTS idx_blood_requests_hospital ON public.blood_requests(hospital_id);
CREATE INDEX IF NOT EXISTS idx_blood_requests_active
    ON public.blood_requests(blood_group_code, country_id, region_id, city_id, urgency_level, status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_donor_responses_request ON public.donor_responses(request_id);
CREATE INDEX IF NOT EXISTS idx_donor_responses_donor ON public.donor_responses(donor_user_id, response_status);

CREATE INDEX IF NOT EXISTS idx_donation_history_donor ON public.donation_history(donor_user_id, donation_date DESC);
CREATE INDEX IF NOT EXISTS idx_donation_history_hospital ON public.donation_history(hospital_id);

CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON public.notifications(user_id, is_read, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_reports_reporter ON public.reports(reporter_user_id);
CREATE INDEX IF NOT EXISTS idx_reports_status ON public.reports(status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_entity ON public.audit_logs(entity_type, entity_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_actor ON public.audit_logs(actor_user_id, created_at DESC);

-- -----------------------------------------------------------------------------
-- 8. UPDATED_AT TRIGGERS
-- -----------------------------------------------------------------------------
DO $$
DECLARE
    tbl text;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'blood_groups', 'countries', 'regions', 'cities', 'districts',
        'users', 'admin_users', 'donor_profiles', 'hospitals',
        'hospital_verifications', 'blood_requests', 'donor_responses',
        'donation_history', 'notifications', 'notification_preferences',
        'reports', 'application_settings'
    ]
    LOOP
        EXECUTE format('DROP TRIGGER IF EXISTS trg_%I_updated_at ON public.%I;', tbl, tbl);
        EXECUTE format(
            'CREATE TRIGGER trg_%I_updated_at BEFORE UPDATE ON public.%I FOR EACH ROW EXECUTE FUNCTION public.set_updated_at();',
            tbl, tbl
        );
    END LOOP;
END $$;

-- -----------------------------------------------------------------------------
-- 9. SECURITY DEFINER AUTHORIZATION HELPERS (Zero RLS Recursion)
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT (SELECT auth.uid()) IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.admin_users au
           WHERE au.user_id = (SELECT auth.uid())
             AND au.is_active = true
       );
$$;

CREATE OR REPLACE FUNCTION public.is_super_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT (SELECT auth.uid()) IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.admin_users au
           WHERE au.user_id = (SELECT auth.uid())
             AND au.is_active = true
             AND au.admin_level = 'super_admin'
       );
$$;

CREATE OR REPLACE FUNCTION public.has_role(target_role public.app_role)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT (SELECT auth.uid()) IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.user_roles ur
           WHERE ur.user_id = (SELECT auth.uid())
             AND ur.role = target_role
       );
$$;

CREATE OR REPLACE FUNCTION public.owns_hospital(target_hospital_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT (SELECT auth.uid()) IS NOT NULL
       AND target_hospital_id IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.hospitals h
           WHERE h.id = target_hospital_id
             AND h.owner_user_id = (SELECT auth.uid())
       );
$$;

CREATE OR REPLACE FUNCTION public.is_verified_hospital_owner(target_hospital_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT (SELECT auth.uid()) IS NOT NULL
       AND target_hospital_id IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.hospitals h
           WHERE h.id = target_hospital_id
             AND h.owner_user_id = (SELECT auth.uid())
             AND h.verification_status = 'verified'
             AND h.is_active = true
       );
$$;

CREATE OR REPLACE FUNCTION public.is_donor_on_request(target_request_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT (SELECT auth.uid()) IS NOT NULL
       AND target_request_id IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.donor_responses dr
           WHERE dr.request_id = target_request_id
             AND dr.donor_user_id = (SELECT auth.uid())
       );
$$;

CREATE OR REPLACE FUNCTION public.can_view_request_responses(target_request_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT (SELECT auth.uid()) IS NOT NULL
       AND target_request_id IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.blood_requests br
           WHERE br.id = target_request_id
             AND (
                 br.requester_user_id = (SELECT auth.uid())
                 OR public.owns_hospital(br.hospital_id)
             )
       );
$$;

REVOKE ALL ON FUNCTION public.is_admin() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.is_super_admin() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.has_role(public.app_role) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.owns_hospital(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.is_verified_hospital_owner(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.is_donor_on_request(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.can_view_request_responses(uuid) FROM PUBLIC;

GRANT EXECUTE ON FUNCTION public.is_admin() TO authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.is_super_admin() TO authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.has_role(public.app_role) TO authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.owns_hospital(uuid) TO authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.is_verified_hospital_owner(uuid) TO authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.is_donor_on_request(uuid) TO authenticated, service_role;
GRANT EXECUTE ON FUNCTION public.can_view_request_responses(uuid) TO authenticated, service_role;

-- -----------------------------------------------------------------------------
-- 10. IMMUTABILITY, ANTI-ESCALATION & AUDIT TRIGGERS
-- -----------------------------------------------------------------------------

-- 10.1 Provision public.users + default non-admin role on auth.users signup
CREATE OR REPLACE FUNCTION public.handle_new_auth_user()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    requested_role_text text;
    safe_role public.app_role := 'patient';
    initial_name text;
    initial_lang text;
BEGIN
    initial_name := coalesce(
        NULLIF(trim(NEW.raw_user_meta_data ->> 'full_name'), ''),
        NULLIF(trim(NEW.raw_user_meta_data ->> 'name'), ''),
        'DHIIG HEL User'
    );
    initial_lang := CASE
        WHEN (NEW.raw_user_meta_data ->> 'preferred_language') IN ('so', 'en')
            THEN NEW.raw_user_meta_data ->> 'preferred_language'
        ELSE 'so'
    END;

    -- Explicitly forbid self-assigned 'admin' role from signup metadata
    requested_role_text := NEW.raw_user_meta_data ->> 'account_type';
    IF requested_role_text IN ('donor', 'patient', 'hospital') THEN
        safe_role := requested_role_text::public.app_role;
    END IF;

    INSERT INTO public.users (
        id, full_name, phone_number, email, preferred_language,
        phone_verified, email_verified, account_status
    ) VALUES (
        NEW.id,
        left(initial_name, 120),
        NEW.phone,
        NEW.email,
        initial_lang,
        (NEW.phone_confirmed_at IS NOT NULL),
        (NEW.email_confirmed_at IS NOT NULL),
        'active'
    )
    ON CONFLICT (id) DO NOTHING;

    INSERT INTO public.user_roles (user_id, role)
    VALUES (NEW.id, safe_role)
    ON CONFLICT (user_id, role) DO NOTHING;

    INSERT INTO public.notification_preferences (user_id)
    VALUES (NEW.id)
    ON CONFLICT (user_id) DO NOTHING;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.handle_new_auth_user();

-- 10.2 Guard privileged columns on public.users
CREATE OR REPLACE FUNCTION public.guard_user_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    IF current_setting('role', true) = 'service_role' OR public.is_admin() THEN
        RETURN NEW;
    END IF;

    NEW.id := OLD.id;
    NEW.phone_verified := OLD.phone_verified;
    NEW.email_verified := OLD.email_verified;
    NEW.created_at := OLD.created_at;

    -- Allow user only to transition themselves to 'deletion_requested'
    IF NEW.account_status IS DISTINCT FROM OLD.account_status THEN
        IF NEW.account_status = 'deletion_requested' AND OLD.account_status = 'active' THEN
            NEW.deletion_requested_at := coalesce(NEW.deletion_requested_at, now());
        ELSE
            RAISE EXCEPTION 'Only administrators may change account_status';
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_guard_user_update ON public.users;
CREATE TRIGGER trg_guard_user_update
    BEFORE UPDATE ON public.users
    FOR EACH ROW EXECUTE FUNCTION public.guard_user_update();

-- 10.3 Guard privileged columns on public.donor_profiles
CREATE OR REPLACE FUNCTION public.guard_donor_profile_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    IF NEW.consent_to_receive_requests IS DISTINCT FROM OLD.consent_to_receive_requests THEN
        NEW.consent_updated_at := now();
    END IF;

    IF current_setting('role', true) = 'service_role' OR public.is_admin() THEN
        RETURN NEW;
    END IF;

    NEW.id := OLD.id;
    NEW.user_id := OLD.user_id;
    NEW.is_verified := OLD.is_verified;
    NEW.verified_by := OLD.verified_by;
    NEW.verified_at := OLD.verified_at;
    NEW.total_donations := OLD.total_donations;
    NEW.created_at := OLD.created_at;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_guard_donor_profile_update ON public.donor_profiles;
CREATE TRIGGER trg_guard_donor_profile_update
    BEFORE UPDATE ON public.donor_profiles
    FOR EACH ROW EXECUTE FUNCTION public.guard_donor_profile_update();

-- 10.4 Guard privileged columns on public.hospitals
CREATE OR REPLACE FUNCTION public.guard_hospital_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    IF current_setting('role', true) = 'service_role' OR public.is_admin() THEN
        RETURN NEW;
    END IF;

    NEW.id := OLD.id;
    NEW.owner_user_id := OLD.owner_user_id;
    NEW.verification_status := OLD.verification_status;
    NEW.verified_by := OLD.verified_by;
    NEW.verified_at := OLD.verified_at;
    NEW.is_active := OLD.is_active;
    NEW.created_at := OLD.created_at;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_guard_hospital_update ON public.hospitals;
CREATE TRIGGER trg_guard_hospital_update
    BEFORE UPDATE ON public.hospitals
    FOR EACH ROW EXECUTE FUNCTION public.guard_hospital_update();

-- 10.5 Sync hospital verification status when admin updates hospital_verifications
CREATE OR REPLACE FUNCTION public.sync_hospital_verification_status()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    IF NEW.status IN ('verified', 'rejected', 'suspended') AND NEW.status IS DISTINCT FROM OLD.status THEN
        UPDATE public.hospitals
        SET verification_status = NEW.status,
            verified_by = CASE WHEN NEW.status = 'verified' THEN NEW.reviewed_by ELSE verified_by END,
            verified_at = CASE WHEN NEW.status = 'verified' THEN coalesce(NEW.reviewed_at, now()) ELSE verified_at END
        WHERE id = NEW.hospital_id;
    END IF;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_sync_hospital_verification ON public.hospital_verifications;
CREATE TRIGGER trg_sync_hospital_verification
    AFTER UPDATE ON public.hospital_verifications
    FOR EACH ROW EXECUTE FUNCTION public.sync_hospital_verification_status();

-- 10.6 Guard workflow fields on public.blood_requests
CREATE OR REPLACE FUNCTION public.guard_blood_request_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    is_verified_hosp boolean;
BEGIN
    IF current_setting('role', true) = 'service_role' OR public.is_admin() THEN
        IF NEW.status = 'fulfilled' AND OLD.status IS DISTINCT FROM 'fulfilled' THEN
            NEW.fulfilled_at := coalesce(NEW.fulfilled_at, now());
        END IF;
        IF NEW.status = 'cancelled' AND OLD.status IS DISTINCT FROM 'cancelled' THEN
            NEW.cancelled_at := coalesce(NEW.cancelled_at, now());
        END IF;
        RETURN NEW;
    END IF;

    NEW.id := OLD.id;
    NEW.requester_user_id := OLD.requester_user_id;
    NEW.reviewed_by := OLD.reviewed_by;
    NEW.reviewed_at := OLD.reviewed_at;
    NEW.review_notes := OLD.review_notes;
    NEW.created_at := OLD.created_at;

    is_verified_hosp := public.is_verified_hospital_owner(OLD.hospital_id);

    IF NEW.status IS DISTINCT FROM OLD.status THEN
        IF NEW.status = 'cancelled' AND OLD.status NOT IN ('fulfilled', 'rejected') THEN
            NEW.cancelled_at := now();
        ELSIF is_verified_hosp AND NEW.status IN ('matching_donors_notified', 'donor_responded', 'fulfilled') THEN
            IF NEW.status = 'fulfilled' THEN
                NEW.fulfilled_at := now();
            END IF;
        ELSE
            RAISE EXCEPTION 'Unauthorized blood request status transition from % to %', OLD.status, NEW.status;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_guard_blood_request_update ON public.blood_requests;
CREATE TRIGGER trg_guard_blood_request_update
    BEFORE UPDATE ON public.blood_requests
    FOR EACH ROW EXECUTE FUNCTION public.guard_blood_request_update();

-- 10.7 Guard notifications updates so users can ONLY toggle is_read / read_at
CREATE OR REPLACE FUNCTION public.guard_notification_update()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
BEGIN
    IF current_setting('role', true) = 'service_role' OR public.is_admin() THEN
        RETURN NEW;
    END IF;

    NEW.id := OLD.id;
    NEW.user_id := OLD.user_id;
    NEW.type := OLD.type;
    NEW.channel := OLD.channel;
    NEW.title_so := OLD.title_so;
    NEW.title_en := OLD.title_en;
    NEW.body_so := OLD.body_so;
    NEW.body_en := OLD.body_en;
    NEW.related_entity_type := OLD.related_entity_type;
    NEW.related_entity_id := OLD.related_entity_id;
    NEW.dedupe_key := OLD.dedupe_key;
    NEW.delivery_status := OLD.delivery_status;
    NEW.sent_at := OLD.sent_at;
    NEW.created_at := OLD.created_at;

    IF NEW.is_read = true AND OLD.is_read = false THEN
        NEW.read_at := coalesce(NEW.read_at, now());
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_guard_notification_update ON public.notifications;
CREATE TRIGGER trg_guard_notification_update
    BEFORE UPDATE ON public.notifications
    FOR EACH ROW EXECUTE FUNCTION public.guard_notification_update();

-- 10.8 Admin / sensitive action audit logger
CREATE OR REPLACE FUNCTION public.log_audit_event()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
DECLARE
    v_entity_id uuid;
    v_actor uuid := (SELECT auth.uid());
    v_actor_role text;
BEGIN
    v_actor_role := CASE
        WHEN current_setting('role', true) = 'service_role' THEN 'service_role'
        WHEN public.is_admin() THEN 'admin'
        ELSE 'authenticated'
    END;

    IF TG_OP = 'DELETE' THEN
        v_entity_id := NULLIF(to_jsonb(OLD) ->> 'id', '')::uuid;
        INSERT INTO public.audit_logs(actor_user_id, actor_role, action, entity_type, entity_id, old_values)
        VALUES (v_actor, v_actor_role, TG_OP, TG_TABLE_NAME, v_entity_id, to_jsonb(OLD));
        RETURN OLD;
    ELSIF TG_OP = 'UPDATE' THEN
        v_entity_id := NULLIF(to_jsonb(NEW) ->> 'id', '')::uuid;
        INSERT INTO public.audit_logs(actor_user_id, actor_role, action, entity_type, entity_id, old_values, new_values)
        VALUES (v_actor, v_actor_role, TG_OP, TG_TABLE_NAME, v_entity_id, to_jsonb(OLD), to_jsonb(NEW));
        RETURN NEW;
    ELSE
        v_entity_id := NULLIF(to_jsonb(NEW) ->> 'id', '')::uuid;
        INSERT INTO public.audit_logs(actor_user_id, actor_role, action, entity_type, entity_id, new_values)
        VALUES (v_actor, v_actor_role, TG_OP, TG_TABLE_NAME, v_entity_id, to_jsonb(NEW));
        RETURN NEW;
    END IF;
END;
$$;

DO $$
DECLARE
    tbl text;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'user_roles', 'admin_users', 'hospitals', 'hospital_verifications',
        'blood_requests', 'reports', 'application_settings'
    ]
    LOOP
        EXECUTE format('DROP TRIGGER IF EXISTS trg_audit_%I ON public.%I;', tbl, tbl);
        EXECUTE format(
            'CREATE TRIGGER trg_audit_%I AFTER INSERT OR UPDATE OR DELETE ON public.%I FOR EACH ROW EXECUTE FUNCTION public.log_audit_event();',
            tbl, tbl
        );
    END LOOP;
END $$;

-- -----------------------------------------------------------------------------
-- 11. ENABLE ROW LEVEL SECURITY ON ALL 19 TABLES
-- -----------------------------------------------------------------------------
ALTER TABLE public.blood_groups             ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.countries                ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.regions                  ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.cities                   ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.districts                ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.users                    ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_roles               ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.admin_users              ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.donor_profiles           ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.hospitals                ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.hospital_verifications   ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.blood_requests           ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.donor_responses          ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.donation_history         ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications            ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notification_preferences ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reports                  ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.audit_logs               ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.application_settings     ENABLE ROW LEVEL SECURITY;

-- Harden default table privileges for anon/authenticated
REVOKE ALL ON public.users, public.user_roles, public.admin_users,
    public.donor_profiles, public.hospital_verifications, public.blood_requests,
    public.donor_responses, public.donation_history, public.notifications,
    public.notification_preferences, public.reports, public.audit_logs
    FROM anon;

-- -----------------------------------------------------------------------------
-- 12. RLS POLICIES
-- -----------------------------------------------------------------------------

-- 12.1 Reference Tables (public read of active rows, admin full management)
-- blood_groups
DROP POLICY IF EXISTS blood_groups_select_public ON public.blood_groups;
CREATE POLICY blood_groups_select_public ON public.blood_groups
    FOR SELECT TO anon, authenticated
    USING (is_active = true OR public.is_admin());

DROP POLICY IF EXISTS blood_groups_admin_all ON public.blood_groups;
CREATE POLICY blood_groups_admin_all ON public.blood_groups
    FOR ALL TO authenticated
    USING (public.is_admin()) WITH CHECK (public.is_admin());

-- countries
DROP POLICY IF EXISTS countries_select_public ON public.countries;
CREATE POLICY countries_select_public ON public.countries
    FOR SELECT TO anon, authenticated
    USING (is_active = true OR public.is_admin());

DROP POLICY IF EXISTS countries_admin_all ON public.countries;
CREATE POLICY countries_admin_all ON public.countries
    FOR ALL TO authenticated
    USING (public.is_admin()) WITH CHECK (public.is_admin());

-- regions
DROP POLICY IF EXISTS regions_select_public ON public.regions;
CREATE POLICY regions_select_public ON public.regions
    FOR SELECT TO anon, authenticated
    USING (is_active = true OR public.is_admin());

DROP POLICY IF EXISTS regions_admin_all ON public.regions;
CREATE POLICY regions_admin_all ON public.regions
    FOR ALL TO authenticated
    USING (public.is_admin()) WITH CHECK (public.is_admin());

-- cities
DROP POLICY IF EXISTS cities_select_public ON public.cities;
CREATE POLICY cities_select_public ON public.cities
    FOR SELECT TO anon, authenticated
    USING (is_active = true OR public.is_admin());

DROP POLICY IF EXISTS cities_admin_all ON public.cities;
CREATE POLICY cities_admin_all ON public.cities
    FOR ALL TO authenticated
    USING (public.is_admin()) WITH CHECK (public.is_admin());

-- districts
DROP POLICY IF EXISTS districts_select_public ON public.districts;
CREATE POLICY districts_select_public ON public.districts
    FOR SELECT TO anon, authenticated
    USING (is_active = true OR public.is_admin());

DROP POLICY IF EXISTS districts_admin_all ON public.districts;
CREATE POLICY districts_admin_all ON public.districts
    FOR ALL TO authenticated
    USING (public.is_admin()) WITH CHECK (public.is_admin());

-- 12.2 users (strictly own row + admin oversight)
DROP POLICY IF EXISTS users_select_own_or_admin ON public.users;
CREATE POLICY users_select_own_or_admin ON public.users
    FOR SELECT TO authenticated
    USING (id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS users_insert_own_or_admin ON public.users;
CREATE POLICY users_insert_own_or_admin ON public.users
    FOR INSERT TO authenticated
    WITH CHECK (
        (id = (SELECT auth.uid()) AND account_status = 'active' AND phone_verified = false AND email_verified = false)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS users_update_own_or_admin ON public.users;
CREATE POLICY users_update_own_or_admin ON public.users
    FOR UPDATE TO authenticated
    USING (id = (SELECT auth.uid()) OR public.is_admin())
    WITH CHECK (id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS users_delete_admin_only ON public.users;
CREATE POLICY users_delete_admin_only ON public.users
    FOR DELETE TO authenticated
    USING (public.is_super_admin());

-- 12.3 user_roles (read own roles; admin-only writes)
DROP POLICY IF EXISTS user_roles_select_own_or_admin ON public.user_roles;
CREATE POLICY user_roles_select_own_or_admin ON public.user_roles
    FOR SELECT TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS user_roles_insert_admin_only ON public.user_roles;
CREATE POLICY user_roles_insert_admin_only ON public.user_roles
    FOR INSERT TO authenticated
    WITH CHECK (public.is_admin() AND (role <> 'admin' OR public.is_super_admin()));

DROP POLICY IF EXISTS user_roles_update_admin_only ON public.user_roles;
CREATE POLICY user_roles_update_admin_only ON public.user_roles
    FOR UPDATE TO authenticated
    USING (public.is_super_admin())
    WITH CHECK (public.is_super_admin());

DROP POLICY IF EXISTS user_roles_delete_admin_only ON public.user_roles;
CREATE POLICY user_roles_delete_admin_only ON public.user_roles
    FOR DELETE TO authenticated
    USING (public.is_super_admin());

-- 12.4 admin_users (active admins can read; super_admin-only writes)
DROP POLICY IF EXISTS admin_users_select_admin_only ON public.admin_users;
CREATE POLICY admin_users_select_admin_only ON public.admin_users
    FOR SELECT TO authenticated
    USING (public.is_admin());

DROP POLICY IF EXISTS admin_users_write_super_admin_only ON public.admin_users;
CREATE POLICY admin_users_write_super_admin_only ON public.admin_users
    FOR ALL TO authenticated
    USING (public.is_super_admin())
    WITH CHECK (public.is_super_admin());

-- 12.5 donor_profiles (strictly own row + admin oversight; discovery via safe RPC below)
DROP POLICY IF EXISTS donor_profiles_select_own_or_admin ON public.donor_profiles;
CREATE POLICY donor_profiles_select_own_or_admin ON public.donor_profiles
    FOR SELECT TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS donor_profiles_insert_own_or_admin ON public.donor_profiles;
CREATE POLICY donor_profiles_insert_own_or_admin ON public.donor_profiles
    FOR INSERT TO authenticated
    WITH CHECK (
        (user_id = (SELECT auth.uid()) AND is_verified = false AND verified_by IS NULL AND verified_at IS NULL AND total_donations = 0)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS donor_profiles_update_own_or_admin ON public.donor_profiles;
CREATE POLICY donor_profiles_update_own_or_admin ON public.donor_profiles
    FOR UPDATE TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin())
    WITH CHECK (user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS donor_profiles_delete_own_or_admin ON public.donor_profiles;
CREATE POLICY donor_profiles_delete_own_or_admin ON public.donor_profiles
    FOR DELETE TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin());

-- 12.6 hospitals (verified active visible in directory; owners manage own; admin oversight)
DROP POLICY IF EXISTS hospitals_select_directory_own_or_admin ON public.hospitals;
CREATE POLICY hospitals_select_directory_own_or_admin ON public.hospitals
    FOR SELECT TO authenticated
    USING (
        (verification_status = 'verified' AND is_active = true)
        OR owner_user_id = (SELECT auth.uid())
        OR public.is_admin()
    );

DROP POLICY IF EXISTS hospitals_insert_owner_or_admin ON public.hospitals;
CREATE POLICY hospitals_insert_owner_or_admin ON public.hospitals
    FOR INSERT TO authenticated
    WITH CHECK (
        (owner_user_id = (SELECT auth.uid()) AND verification_status = 'pending' AND verified_by IS NULL AND verified_at IS NULL AND is_active = true)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS hospitals_update_owner_or_admin ON public.hospitals;
CREATE POLICY hospitals_update_owner_or_admin ON public.hospitals
    FOR UPDATE TO authenticated
    USING (owner_user_id = (SELECT auth.uid()) OR public.is_admin())
    WITH CHECK (owner_user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS hospitals_delete_admin_only ON public.hospitals;
CREATE POLICY hospitals_delete_admin_only ON public.hospitals
    FOR DELETE TO authenticated
    USING (public.is_admin());

-- 12.7 hospital_verifications (owner submits pending & reads own; admin reviews)
DROP POLICY IF EXISTS hospital_verif_select_own_or_admin ON public.hospital_verifications;
CREATE POLICY hospital_verif_select_own_or_admin ON public.hospital_verifications
    FOR SELECT TO authenticated
    USING (
        submitted_by = (SELECT auth.uid())
        OR public.owns_hospital(hospital_id)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS hospital_verif_insert_owner_or_admin ON public.hospital_verifications;
CREATE POLICY hospital_verif_insert_owner_or_admin ON public.hospital_verifications
    FOR INSERT TO authenticated
    WITH CHECK (
        (
            submitted_by = (SELECT auth.uid())
            AND public.owns_hospital(hospital_id)
            AND status = 'pending'
            AND reviewed_by IS NULL
            AND reviewed_at IS NULL
        )
        OR public.is_admin()
    );

DROP POLICY IF EXISTS hospital_verif_update_admin_only ON public.hospital_verifications;
CREATE POLICY hospital_verif_update_admin_only ON public.hospital_verifications
    FOR UPDATE TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS hospital_verif_delete_admin_only ON public.hospital_verifications;
CREATE POLICY hospital_verif_delete_admin_only ON public.hospital_verifications
    FOR DELETE TO authenticated
    USING (public.is_admin());

-- 12.8 blood_requests (own / owning hospital / notified donor read; own / admin write)
DROP POLICY IF EXISTS blood_requests_select_scoped ON public.blood_requests;
CREATE POLICY blood_requests_select_scoped ON public.blood_requests
    FOR SELECT TO authenticated
    USING (
        requester_user_id = (SELECT auth.uid())
        OR public.owns_hospital(hospital_id)
        OR public.is_donor_on_request(id)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS blood_requests_insert_own_or_admin ON public.blood_requests;
CREATE POLICY blood_requests_insert_own_or_admin ON public.blood_requests
    FOR INSERT TO authenticated
    WITH CHECK (
        (
            requester_user_id = (SELECT auth.uid())
            AND status = 'submitted'
            AND reviewed_by IS NULL
            AND reviewed_at IS NULL
            AND (hospital_id IS NULL OR public.owns_hospital(hospital_id) OR EXISTS (
                SELECT 1 FROM public.hospitals h
                WHERE h.id = hospital_id AND h.verification_status = 'verified' AND h.is_active = true
            ))
        )
        OR public.is_admin()
    );

DROP POLICY IF EXISTS blood_requests_update_own_hosp_or_admin ON public.blood_requests;
CREATE POLICY blood_requests_update_own_hosp_or_admin ON public.blood_requests
    FOR UPDATE TO authenticated
    USING (
        requester_user_id = (SELECT auth.uid())
        OR public.owns_hospital(hospital_id)
        OR public.is_admin()
    )
    WITH CHECK (
        requester_user_id = (SELECT auth.uid())
        OR public.owns_hospital(hospital_id)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS blood_requests_delete_admin_only ON public.blood_requests;
CREATE POLICY blood_requests_delete_admin_only ON public.blood_requests
    FOR DELETE TO authenticated
    USING (public.is_admin());

-- 12.9 donor_responses (donor reads/updates own; requester/hospital reads for their request; admin full)
DROP POLICY IF EXISTS donor_responses_select_scoped ON public.donor_responses;
CREATE POLICY donor_responses_select_scoped ON public.donor_responses
    FOR SELECT TO authenticated
    USING (
        donor_user_id = (SELECT auth.uid())
        OR public.can_view_request_responses(request_id)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS donor_responses_insert_donor_or_admin ON public.donor_responses;
CREATE POLICY donor_responses_insert_donor_or_admin ON public.donor_responses
    FOR INSERT TO authenticated
    WITH CHECK (
        (
            donor_user_id = (SELECT auth.uid())
            AND EXISTS (
                SELECT 1 FROM public.donor_profiles dp
                WHERE dp.id = donor_profile_id AND dp.user_id = (SELECT auth.uid())
            )
            AND EXISTS (
                SELECT 1 FROM public.blood_requests br
                WHERE br.id = request_id AND br.status IN ('approved', 'matching_donors_notified', 'donor_responded')
            )
        )
        OR public.is_admin()
    );

DROP POLICY IF EXISTS donor_responses_update_donor_or_admin ON public.donor_responses;
CREATE POLICY donor_responses_update_donor_or_admin ON public.donor_responses
    FOR UPDATE TO authenticated
    USING (donor_user_id = (SELECT auth.uid()) OR public.is_admin())
    WITH CHECK (donor_user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS donor_responses_delete_admin_only ON public.donor_responses;
CREATE POLICY donor_responses_delete_admin_only ON public.donor_responses
    FOR DELETE TO authenticated
    USING (public.is_admin());

-- 12.10 donation_history (donor reads own; verified hospital logs/reads its own; admin full)
DROP POLICY IF EXISTS donation_history_select_scoped ON public.donation_history;
CREATE POLICY donation_history_select_scoped ON public.donation_history
    FOR SELECT TO authenticated
    USING (
        donor_user_id = (SELECT auth.uid())
        OR public.is_verified_hospital_owner(hospital_id)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS donation_history_insert_hosp_or_admin ON public.donation_history;
CREATE POLICY donation_history_insert_hosp_or_admin ON public.donation_history
    FOR INSERT TO authenticated
    WITH CHECK (
        (
            public.is_verified_hospital_owner(hospital_id)
            AND created_by = (SELECT auth.uid())
        )
        OR public.is_admin()
    );

DROP POLICY IF EXISTS donation_history_update_admin_only ON public.donation_history;
CREATE POLICY donation_history_update_admin_only ON public.donation_history
    FOR UPDATE TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS donation_history_delete_admin_only ON public.donation_history;
CREATE POLICY donation_history_delete_admin_only ON public.donation_history
    FOR DELETE TO authenticated
    USING (public.is_admin());

-- 12.11 notifications (own read & mark-read only; admin creates/manages)
DROP POLICY IF EXISTS notifications_select_own_or_admin ON public.notifications;
CREATE POLICY notifications_select_own_or_admin ON public.notifications
    FOR SELECT TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS notifications_insert_admin_only ON public.notifications;
CREATE POLICY notifications_insert_admin_only ON public.notifications
    FOR INSERT TO authenticated
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS notifications_update_own_or_admin ON public.notifications;
CREATE POLICY notifications_update_own_or_admin ON public.notifications
    FOR UPDATE TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin())
    WITH CHECK (user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS notifications_delete_own_or_admin ON public.notifications;
CREATE POLICY notifications_delete_own_or_admin ON public.notifications
    FOR DELETE TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin());

-- 12.12 notification_preferences (strictly own row + admin oversight)
DROP POLICY IF EXISTS notif_prefs_select_own_or_admin ON public.notification_preferences;
CREATE POLICY notif_prefs_select_own_or_admin ON public.notification_preferences
    FOR SELECT TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS notif_prefs_insert_own_or_admin ON public.notification_preferences;
CREATE POLICY notif_prefs_insert_own_or_admin ON public.notification_preferences
    FOR INSERT TO authenticated
    WITH CHECK (user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS notif_prefs_update_own_or_admin ON public.notification_preferences;
CREATE POLICY notif_prefs_update_own_or_admin ON public.notification_preferences
    FOR UPDATE TO authenticated
    USING (user_id = (SELECT auth.uid()) OR public.is_admin())
    WITH CHECK (user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS notif_prefs_delete_admin_only ON public.notification_preferences;
CREATE POLICY notif_prefs_delete_admin_only ON public.notification_preferences
    FOR DELETE TO authenticated
    USING (public.is_admin());

-- 12.13 reports (reporter submits open report & views own; admin full oversight)
DROP POLICY IF EXISTS reports_select_own_or_admin ON public.reports;
CREATE POLICY reports_select_own_or_admin ON public.reports
    FOR SELECT TO authenticated
    USING (reporter_user_id = (SELECT auth.uid()) OR public.is_admin());

DROP POLICY IF EXISTS reports_insert_own_or_admin ON public.reports;
CREATE POLICY reports_insert_own_or_admin ON public.reports
    FOR INSERT TO authenticated
    WITH CHECK (
        (reporter_user_id = (SELECT auth.uid()) AND status = 'open' AND resolved_by IS NULL AND resolved_at IS NULL)
        OR public.is_admin()
    );

DROP POLICY IF EXISTS reports_update_admin_only ON public.reports;
CREATE POLICY reports_update_admin_only ON public.reports
    FOR UPDATE TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS reports_delete_admin_only ON public.reports;
CREATE POLICY reports_delete_admin_only ON public.reports
    FOR DELETE TO authenticated
    USING (public.is_admin());

-- 12.14 audit_logs (immutable append-only; admin SELECT only, zero UPDATE/DELETE)
DROP POLICY IF EXISTS audit_logs_select_admin_only ON public.audit_logs;
CREATE POLICY audit_logs_select_admin_only ON public.audit_logs
    FOR SELECT TO authenticated
    USING (public.is_admin());

-- 12.15 application_settings (public keys readable; admin manages all)
DROP POLICY IF EXISTS app_settings_select_public_or_admin ON public.application_settings;
CREATE POLICY app_settings_select_public_or_admin ON public.application_settings
    FOR SELECT TO anon, authenticated
    USING (is_public = true OR public.is_admin());

DROP POLICY IF EXISTS app_settings_admin_all ON public.application_settings;
CREATE POLICY app_settings_admin_all ON public.application_settings
    FOR ALL TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

-- -----------------------------------------------------------------------------
-- 13. PRIVACY-SAFE DONOR DISCOVERY RPC (No Phone/Email/Age Leakage)
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.search_public_donors(
    p_blood_group_code text,
    p_country_id uuid DEFAULT NULL,
    p_region_id uuid DEFAULT NULL,
    p_city_id uuid DEFAULT NULL,
    p_district_id uuid DEFAULT NULL,
    p_only_available boolean DEFAULT true,
    p_only_verified boolean DEFAULT false,
    p_limit integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    donor_profile_id uuid,
    display_name text,
    blood_group_code text,
    country_id uuid,
    region_id uuid,
    city_id uuid,
    district_id uuid,
    availability_status public.availability_status,
    is_verified boolean
)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, pg_temp
AS $$
    SELECT
        dp.id AS donor_profile_id,
        dp.display_name,
        dp.blood_group_code,
        dp.country_id,
        dp.region_id,
        dp.city_id,
        dp.district_id,
        dp.availability_status,
        dp.is_verified
    FROM public.donor_profiles dp
    WHERE (SELECT auth.uid()) IS NOT NULL
      AND dp.consent_to_receive_requests = true
      AND dp.blood_group_code = p_blood_group_code
      AND (p_country_id IS NULL OR dp.country_id = p_country_id)
      AND (p_region_id IS NULL OR dp.region_id = p_region_id)
      AND (p_city_id IS NULL OR dp.city_id = p_city_id)
      AND (p_district_id IS NULL OR dp.district_id = p_district_id)
      AND (NOT p_only_available OR dp.availability_status = 'available')
      AND (NOT p_only_verified OR dp.is_verified = true)
    ORDER BY dp.is_verified DESC, (dp.availability_status = 'available') DESC, dp.updated_at DESC
    LIMIT LEAST(GREATEST(p_limit, 1), 50)
    OFFSET GREATEST(p_offset, 0);
$$;

REVOKE ALL ON FUNCTION public.search_public_donors(text, uuid, uuid, uuid, uuid, boolean, boolean, integer, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.search_public_donors(text, uuid, uuid, uuid, uuid, boolean, boolean, integer, integer) TO authenticated;

-- -----------------------------------------------------------------------------
-- 14. INITIAL REFERENCE SEED DATA
-- -----------------------------------------------------------------------------
INSERT INTO public.blood_groups (code, display_name_so, display_name_en, can_donate_to, can_receive_from, sort_order) VALUES
    ('O-',  'Nooca O- (Deeq-bixiye Guud)', 'O Negative (Universal Donor)', ARRAY['O-','O+','A-','A+','B-','B+','AB-','AB+'], ARRAY['O-'], 1),
    ('O+',  'Nooca O+', 'O Positive', ARRAY['O+','A+','B+','AB+'], ARRAY['O-','O+'], 2),
    ('A-',  'Nooca A-', 'A Negative', ARRAY['A-','A+','AB-','AB+'], ARRAY['O-','A-'], 3),
    ('A+',  'Nooca A+', 'A Positive', ARRAY['A+','AB+'], ARRAY['O-','O+','A-','A+'], 4),
    ('B-',  'Nooca B-', 'B Negative', ARRAY['B-','B+','AB-','AB+'], ARRAY['O-','B-'], 5),
    ('B+',  'Nooca B+', 'B Positive', ARRAY['B+','AB+'], ARRAY['O-','O+','B-','B+'], 6),
    ('AB-', 'Nooca AB-', 'AB Negative', ARRAY['AB-','AB+'], ARRAY['O-','A-','B-','AB-'], 7),
    ('AB+', 'Nooca AB+ (Qaate Guud)', 'AB Positive (Universal Recipient)', ARRAY['AB+'], ARRAY['O-','O+','A-','A+','B-','B+','AB-','AB+'], 8)
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.countries (code, name_so, name_en, phone_prefix) VALUES
    ('SO', 'Soomaaliya', 'Somalia', '+252'),
    ('SL', 'Somaliland', 'Somaliland', '+252')
ON CONFLICT (code) DO NOTHING;

INSERT INTO public.application_settings (key, value, description, is_public) VALUES
    ('default_language', '"so"'::jsonb, 'Default application locale (so or en)', true),
    ('supported_languages', '["so","en"]'::jsonb, 'Enabled interface languages', true),
    ('medical_disclaimer_required', 'true'::jsonb, 'Show clinical eligibility & blood-bank notice', true),
    ('require_admin_request_approval', 'true'::jsonb, 'Require admin/hospital review before broadcasting emergency alerts', false)
ON CONFLICT (key) DO NOTHING;
