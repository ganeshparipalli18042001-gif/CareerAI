ALTER TABLE user_profiles
ALTER COLUMN experience_years
TYPE DOUBLE PRECISION
USING experience_years::DOUBLE PRECISION;
