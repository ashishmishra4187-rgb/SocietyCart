-- Trusted operator only. Check the verified contact and society before running.
\set ON_ERROR_STOP on
\prompt 'Verified resident UUID: ' resident
\prompt 'Society UUID: ' society
\prompt 'Verified phone: ' phone
UPDATE residents SET role = 'SHOPKEEPER'
WHERE id = :'resident' AND society_id = :'society' AND phone = :'phone'
  AND active AND role = 'RESIDENT'
RETURNING id, society_id, role;
