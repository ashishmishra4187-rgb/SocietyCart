-- Run with psql in the production database as a trusted operator.
\set ON_ERROR_STOP on
\prompt 'Society name: ' name
\prompt 'Society code: ' code
\prompt 'Address: ' address
\prompt 'City: ' city
\prompt 'State: ' state
\prompt 'Postal code: ' postal
\prompt 'Latitude: ' lat
\prompt 'Longitude: ' lon
INSERT INTO societies(id,name,society_code,address_line,city,state,postal_code,latitude,longitude)
VALUES(gen_random_uuid(), :'name', :'code', :'address', :'city', :'state', :'postal', :'lat', :'lon')
RETURNING id, name;
