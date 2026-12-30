-- V25: se ejecuta después de abrir la escritura multi-localización.
ALTER TABLE attachments DROP CONSTRAINT ck_attachments_size;
ALTER TABLE attachments ADD CONSTRAINT ck_attachments_size CHECK (size > 0 AND size <= 104857600);
