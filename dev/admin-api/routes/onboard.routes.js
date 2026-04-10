'use strict';

const express            = require('express');
const { body, validationResult } = require('express-validator');
const { v4: uuidv4 }     = require('uuid');
const crypto             = require('crypto');
const fs                 = require('fs');
const path               = require('path');
const { Pool }           = require('pg');
const { requireAdminToken } = require('../middleware/auth.middleware');
const logger             = require('../logger');

const router = express.Router();

// ── Database Connection Pool ─────────────────────────────────────────────
const pool = new Pool({
  host:     process.env.DB_HOST     || 'localhost',
  port:     parseInt(process.env.DB_PORT || '5432'),
  user:     process.env.DB_USER     || 'postgres',
  password: process.env.DB_PASSWORD || 'postgres',
  database: process.env.DB_NAME     || 'postgres',
  max:      10,
  idleTimeoutMillis: 30000,
});

// Validate connection on startup
pool.query('SELECT 1').then(() => logger.info('[DB] PostgreSQL connection established.'))
  .catch(err => logger.error('[DB] Failed to connect to PostgreSQL:', err));

// ── Validation Rules ──────────────────────────────────────────────────────
const onboardValidationRules = [
  body('name')
    .trim().notEmpty().withMessage('Tenant name is required.')
    .isLength({ max: 255 }).withMessage('Name must be 255 characters or fewer.'),
  body('welcome_message')
    .optional().trim().isLength({ max: 1000 }).withMessage('Welcome message too long.'),
];

/**
 * POST /admin/onboard
 * Protected by x-admin-token header.
 * Creates a new tenant record and its file-system ingestion directory.
 */
router.post(
  '/onboard',
  requireAdminToken,
  onboardValidationRules,
  async (req, res, next) => {
    // 1. Validate request body
    const errors = validationResult(req);
    if (!errors.isEmpty()) {
      return res.status(400).json({ errors: errors.array() });
    }

    const { name, welcome_message } = req.body;
    const tenantId     = uuidv4();
    const apiKey       = crypto.randomBytes(32).toString('hex'); // 64-char hex API key
    const storageRoot  = process.env.TENANT_STORAGE_ROOT || './storage/tenants';
    const dirPath      = path.join(storageRoot, tenantId);

    const client = await pool.connect();
    try {
      await client.query('BEGIN');

      // 2. Check for duplicate name
      const existing = await client.query(
        'SELECT id FROM chatbot.tenants WHERE name = $1',
        [name]
      );
      if (existing.rows.length > 0) {
        await client.query('ROLLBACK');
        return res.status(409).json({ error: `Tenant with name '${name}' already exists.` });
      }

      // 3. Create physical directory for document ingestion
      fs.mkdirSync(dirPath, { recursive: true });
      logger.info(`[ONBOARD] Created tenant directory: ${dirPath}`);

      // 4. Insert tenant record
      const result = await client.query(
        `INSERT INTO chatbot.tenants (id, name, api_key, welcome_message, directory_path)
         VALUES ($1, $2, $3, $4, $5)
         RETURNING id, name, api_key, welcome_message, directory_path, created_at`,
        [
          tenantId,
          name,
          apiKey,
          welcome_message || 'Hello! How can I assist you today?',
          dirPath,
        ]
      );

      await client.query('COMMIT');

      const tenant = result.rows[0];
      logger.info(`[ONBOARD] Tenant '${name}' onboarded successfully. ID: ${tenantId}`);

      return res.status(201).json({
        message:  'Tenant onboarded successfully.',
        tenant: {
          id:              tenant.id,
          name:            tenant.name,
          api_key:         tenant.api_key,
          welcome_message: tenant.welcome_message,
          directory_path:  tenant.directory_path,
          created_at:      tenant.created_at,
        },
        instructions: {
          next_step: `Upload documents to the directory: ${dirPath}`,
          chat_header: 'Use the api_key as the X-Api-Key header in all chat API requests.',
        },
      });

    } catch (err) {
      await client.query('ROLLBACK');
      // Clean up the directory if the DB insert failed
      if (fs.existsSync(dirPath)) {
        fs.rmSync(dirPath, { recursive: true, force: true });
      }
      logger.error(`[ONBOARD] Failed to onboard tenant '${name}':`, err);
      next(err);
    } finally {
      client.release();
    }
  }
);

/**
 * GET /admin/tenants
 * Returns list of all tenants (excludes api_key for security).
 */
router.get('/tenants', requireAdminToken, async (_req, res, next) => {
  try {
    const result = await pool.query(
      'SELECT id, name, welcome_message, directory_path, created_at FROM chatbot.tenants ORDER BY created_at DESC'
    );
    res.json({ tenants: result.rows, total: result.rowCount });
  } catch (err) {
    next(err);
  }
});

/**
 * DELETE /admin/tenants/:id
 * Soft-deletes (or hard-deletes) a tenant by ID.
 */
router.delete('/tenants/:id', requireAdminToken, async (req, res, next) => {
  const { id } = req.params;
  const client = await pool.connect();
  try {
    await client.query('BEGIN');
    const result = await client.query(
      'DELETE FROM chatbot.tenants WHERE id = $1 RETURNING id, name, directory_path',
      [id]
    );
    if (result.rowCount === 0) {
      await client.query('ROLLBACK');
      return res.status(404).json({ error: `Tenant with ID '${id}' not found.` });
    }
    await client.query('COMMIT');
    const deleted = result.rows[0];
    logger.warn(`[ADMIN] Tenant '${deleted.name}' (${deleted.id}) deleted.`);
    res.json({ message: `Tenant '${deleted.name}' deleted.`, id: deleted.id });
  } catch (err) {
    await client.query('ROLLBACK');
    next(err);
  } finally {
    client.release();
  }
});

module.exports = router;
