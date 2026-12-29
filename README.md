# GramConnect

Digital Complaint Portal for Gram Panchayat.

## Status
Planning/documentation phase completed. No application code implemented yet.

## Repository structure
- `backend/` - Spring Boot API (planned)
- `frontend/` - React + Vite + Tailwind web app (planned)
- `documentation/` - architecture and planning documents

## Planning document
See `documentation/ARCHITECTURE_AND_PLAN.md` for:
- system/frontend/backend architecture
- ER diagram and database design
- API endpoints
- authentication/authorization design
- complaint workflow
- phased development plan
- testing and deployment strategy

## Approved defaults
- Frontend: Vite + React + Tailwind
- Auth: JWT access token + httpOnly refresh-token flow
- Complaint closure: Admin closes resolved complaints
- Notifications v1: in-app only
- Reports v1: CSV export

## Next step
Phase 1 (Backend foundation) starts only after explicit approval.
