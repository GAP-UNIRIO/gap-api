import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';

const protocol = await readFile('src/main/resources/db/migration/V10__order_protocol.sql', 'utf8');
const availability = await readFile('src/main/resources/db/migration/V11__order_type_availability.sql', 'utf8');
const sensitive = await readFile('src/main/resources/db/migration/V12__order_sensitive_data.sql', 'utf8');

test('@spec:AC-228 V10 cria sigla única no curso, contador por curso e ano e protocolo único opcional', () => {
  assert.match(protocol, /alter table courses\s+add column acronym varchar\(10\)\s*;/i);
  assert.match(protocol, /unique\s*\(\s*acronym\s*\)/i);
  assert.match(protocol, /create table protocol_counters\s*\(/i);
  assert.match(protocol, /primary key\s*\(\s*course_id\s*,\s*year\s*\)/i);
  assert.match(protocol, /alter table orders\s+add column protocol_number varchar\(30\)\s*;/i);
  assert.match(protocol, /unique\s*\(\s*protocol_number\s*\)/i);
  assert.doesNotMatch(protocol, /protocol_number[^;]*not null/i, 'solicitações antigas continuam sem protocolo');
});

test('@spec:AC-233 V11 cria a abertura por curso e tipo de solicitação', () => {
  assert.match(availability, /create table order_type_availability\s*\(/i);
  assert.match(availability, /unique\s*\(\s*course_id\s*,\s*order_type\s*\)/i);
  assert.match(availability, /is_open boolean not null/i);
  assert.match(availability, /foreign key\s*\(\s*course_id\s*\)\s+references courses\s*\(\s*id\s*\)/i);
  assert.match(availability, /foreign key\s*\(\s*updated_by_id\s*\)\s+references users\s*\(\s*id\s*\)/i);
});

test('@spec:AC-237 V12 guarda dados sensíveis em tabela própria removida junto com a solicitação', () => {
  assert.match(sensitive, /create table order_sensitive_data\s*\(/i);
  assert.match(sensitive, /data jsonb not null/i);
  assert.match(sensitive, /foreign key\s*\(\s*order_id\s*\)\s+references orders\s*\(\s*id\s*\)\s+on delete cascade/i);
});
