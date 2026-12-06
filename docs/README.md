# Project Documentation

These documents describe the current application and its implementation limits.

| Document | Contents |
|---|---|
| [Actors and scope](01-actors-and-scope.md) | Roles, access boundaries, and project scope |
| [Architecture and modules](02-architecture-and-modules.md) | Application structure, tenant handling, and local risk model |
| [Account takeover workflow](03-ato-workflow.md) | Login assessment, replay response, incidents, containment, and recovery |
| [Database design](04-database-design.md) | Implemented entity tables and schema limitations |
| [API reference](05-api-design.md) | Routes, access rules, risk response fields, and configuration |
| [Threat scenarios](06-threat-scenarios.md) | Functional security checks and limitations |

`database/schema_draft.sql` is a design draft; Hibernate manages the current entity schema. AWS deployment and snapshot recovery are not implemented.
