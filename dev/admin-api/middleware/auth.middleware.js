'use strict';

const logger = require('../logger');

/**
 * Middleware: Validates the pre-shared admin token from the X-Admin-Token header.
 * The token is loaded from config.properties at startup.
 */
function requireAdminToken(req, res, next) {
  const EXPECTED_TOKEN = process.env.ADMIN_API_TOKEN;

  if (!EXPECTED_TOKEN) {
    logger.error('ADMIN_API_TOKEN is not configured. Server misconfiguration.');
    return res.status(500).json({ error: 'Server misconfiguration: admin token not set.' });
  }

  const providedToken = req.headers['x-admin-token'];

  if (!providedToken) {
    logger.warn(`[AUTH] Missing X-Admin-Token header. IP: ${req.ip}`);
    return res.status(401).json({ error: 'Unauthorized: missing X-Admin-Token header.' });
  }

  // Use timing-safe comparison to prevent timing attacks
  const crypto = require('crypto');
  const expectedBuf = Buffer.from(EXPECTED_TOKEN);
  const providedBuf = Buffer.from(providedToken);

  if (expectedBuf.length !== providedBuf.length ||
      !crypto.timingSafeEqual(expectedBuf, providedBuf)) {
    logger.warn(`[AUTH] Invalid admin token. IP: ${req.ip}`);
    return res.status(403).json({ error: 'Forbidden: invalid admin token.' });
  }

  next();
}

module.exports = { requireAdminToken };
