-- V33: Retira el módulo de tarifas, suscripciones, créditos y pagos (V29).
-- Nunca se edita V29 porque ya fue aplicada; se eliminan los objetos en orden inverso de FK.

DROP TABLE IF EXISTS payment_intents;
DROP TABLE IF EXISTS project_entitlements;
DROP TRIGGER IF EXISTS trg_credit_movements_inmutable ON credit_movements;
DROP TABLE IF EXISTS credit_movements;
DROP FUNCTION IF EXISTS credit_movements_solo_se_anaden();
DROP TABLE IF EXISTS credit_accounts;
DROP TABLE IF EXISTS account_subscriptions;
DROP TABLE IF EXISTS plan_capabilities;
DROP TABLE IF EXISTS plans;
DROP TABLE IF EXISTS capabilities;
