'use strict';

const express       = require('express');
const helmet        = require('helmet');
const morgan        = require('morgan');
const cors          = require('cors');
const rateLimit     = require('express-rate-limit');
const swaggerUi     = require('swagger-ui-express');
const YAML          = require('yamljs');
const path          = require('path');
const logger        = require('./logger');

// Load config
require('dotenv').config({ path: path.join(__dirname, 'config.properties') });

const app = express();
const PORT = process.env.SERVER_PORT || 3000;

// ── Security & Middleware ──────────────────────────────────────────────
app.use(helmet());
app.use(cors({ origin: process.env.CORS_ORIGIN || '*' }));
app.use(express.json({ limit: '1mb' }));
app.use(morgan('combined', { stream: { write: (msg) => logger.http(msg.trim()) } }));

// Global rate limiter — 100 requests per 15 minutes per IP
app.use(rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 100,
  standardHeaders: true,
  legacyHeaders: false,
  message: { error: 'Too many requests, please try again later.' },
}));

// ── Swagger UI ──────────────────────────────────────────────────────────
const swaggerDoc = YAML.load(path.join(__dirname, 'swagger', 'swagger.yaml'));
app.use('/api-docs', swaggerUi.serve, swaggerUi.setup(swaggerDoc, {
  customSiteTitle: 'PerkChat Admin API',
}));

// ── Routes ──────────────────────────────────────────────────────────────
const onboardRoutes = require('./routes/onboard.routes');
app.use('/admin', onboardRoutes);

// ── Health Check ─────────────────────────────────────────────────────────
app.get('/health', (_req, res) => {
  res.json({ status: 'UP', service: 'perkchat-admin-api', timestamp: new Date().toISOString() });
});

// ── 404 Handler ───────────────────────────────────────────────────────────
app.use((_req, res) => {
  res.status(404).json({ error: 'Not Found' });
});

// ── Global Error Handler ──────────────────────────────────────────────────
// eslint-disable-next-line no-unused-vars
app.use((err, _req, res, _next) => {
  logger.error(`Unhandled error: ${err.message}`, { stack: err.stack });
  const status = err.status || 500;
  res.status(status).json({
    error: err.message || 'Internal Server Error',
    ...(process.env.NODE_ENV !== 'production' && { stack: err.stack }),
  });
});

// ── Start ─────────────────────────────────────────────────────────────────
app.listen(PORT, () => {
  logger.info(`PerkChat Admin API listening on port ${PORT}`);
  logger.info(`Swagger UI available at http://localhost:${PORT}/api-docs`);
});

module.exports = app; // For testing
