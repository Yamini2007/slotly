-- Phase 1 baseline migration
-- Enable btree_gist so Phase 4 can enforce non-overlapping bookings per business at the DB level.
CREATE EXTENSION IF NOT EXISTS btree_gist;
