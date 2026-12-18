# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

- **R&D and Formulators:** Build and compare multi-level recipes, packaging, yields, losses, and trials in food, beverage, and cosmetics; need instant recalculation of cost, nutrition, allergens, and compliance on save.
- **Quality and Regulatory Managers:** Validate product specifications, ingredient lists (QUID, INCI), nutritional and eco-design scores (Nutri-Score, PPWR, Ecobalyse), and multi-country regulatory verdicts.
- **Project and Packaging Managers:** Track product development from brief to launch across tasks, Gantt/Kanban/workload views, and deliverables.
- **External Suppliers (via `becpg-supplier-portal`):** Complete raw material and packaging sheets, upload certificates, and respond to qualification requests in their own language.
- **Administrators and Power Users (including `becpg-ai`):** Configure data models, templates, labelling rules, access rights, and review AI-assisted drafts before accepting or rejecting them.

## Product Purpose

beCPG is an all-in-one Product Lifecycle Management (PLM) suite for formulated consumer goods (food, beverage, bakery, dairy, confectionery, ingredients, food supplements, cosmetics, and personal care). It centralizes recipes, packaging, specifications, regulatory data, quality, projects, and supplier collaboration so that changing a single raw material immediately recalculates costs, nutrition, allergens, labels, and market compliance across the entire product portfolio.

Success means eliminating week-long spreadsheet and email cycles while preserving full traceability, auditability, and deterministic trust in every calculated value.

This product record is shared across **beCPG PLM (Share)**, **beCPG AI (`becpg-ai`)**, and **beCPG Supplier Portal (`becpg-supplier-portal`)**.

## Positioning

- **Only open-source PLM tailored to food and cosmetics:** Turnkey formulation, labelling, regulatory compliance, eco-design, quality, projects, and supplier portal ship in the standard product rather than paid add-ons.
- **Sovereign by design:** Open-source core (GNU LGPL v3 Community Edition, Enterprise subscription), deployable on-premises, in any cloud (Docker/Kubernetes), or in European/US SaaS. AI can run on self-hosted models and customer data is never used for training.
- **Deterministic engines, human-in-the-loop AI:** Nutrition, labelling, compliance, and costs are computed by deterministic, auditable engines. The AI assistant (`becpg-ai` / Chef AI) searches, reads, and drafts; a human explicitly accepts or rejects every proposal.
- **Not a CAD / discrete-manufacturing PLM:** Built for process and formulated industries, not mechanical or electronic engineering.

## Operating Context

- Long daily desktop sessions in R&D offices, quality labs, and factories, often shared live on meeting-room monitors and video projectors.
- High-density tabular data (bills of materials, nutritional tables, allergen matrices, regulatory verdicts, project schedules) with portfolios scaling from small SME catalogs to tens of thousands of formulas across multi-site, multi-brand, multi-country groups.
- Multilingual operations: UI translated into 11+ languages (English, French, German, Italian, Spanish, Portuguese, Russian, Swedish, Finnish, Turkish, Japanese) and product/label data authored in any language and regional variant, including RTL scripts (`ar`, etc.).

## Capabilities and Constraints

- **Core domains:** Product data (finished products, raw materials, semi-finished, packaging, suppliers, customers with versions, branches, change orders), multi-level formulation and recipe solver, global labelling (Nutri-Score, NutrInform, US/CA Nutrition Facts, INCI, PIF), regulatory compliance, packaging & eco-design (PPWR, Citeo, Ecobalyse), quality/non-conformities, projects (Gantt, Kanban, workload, burn chart), BI, and supplier portal.
- **Technical constraints:** Core Share UI runs on Alfresco Share (YUI 2, Aikau, Dijit, ES5 JavaScript, CSS custom properties) alongside modern sibling web apps (`becpg-ai`, `becpg-supplier-portal`).
- **Release cadence:** One major and three minor releases per year; three major versions maintained in parallel.

## Brand Commitments

- **Publisher & Name:** beCPG (founded 2010, open source since 2014, Montrouge, France) - both publisher and integrator of its own PLM.
- **Voice:** Direct, concrete, domain-fluent, transparent, and understated. Never hype AI over deterministic calculation accuracy.
- **Assets:** Official logos and theme assets live in `becpg-enterprise/becpg-enterprise-share/src/main/assembly/web/themes/`; product screenshots live in `docs/screenshots/`.

## Evidence on Hand

- Over 120 manufacturers use beCPG daily, from SMEs to international groups (`https://www.becpg.net/who-are-we/customers-references/`).
- Demo screenshots in `docs/screenshots/` (`hero.webp`, `tile-repository.webp`, `tile-regulatory.webp`, `tile-packaging.webp`, `tile-projects.webp`, `tile-supplier-portal.webp`, `tile-bi.webp`) using fictitious product, brand, supplier, and people names.
- **Absence to respect:** Do not fabricate customer quotes, unnamed benchmark percentages, pricing tiers, or compliance certifications not explicitly provided.

## Product Principles

1. **Deterministic truth first:** Calculated numbers (nutrition, allergens, cost, compliance) must always be traceable, scannable, and clearly distinguished from AI drafts or user overrides.
2. **Density without fatigue:** Support expert workflows over dense tables and long daily sessions with calm hierarchy and zero decorative noise.
3. **One product family across apps:** `becpg`, `becpg-ai`, and `becpg-supplier-portal` share the same terminology, operational clarity, and predictability.
4. **Sovereign and inspectable:** Avoid opaque black boxes; users must always see why a verdict, alert, or score was produced.
5. **Multilingual by default:** Layouts and controls must tolerate expanded translations, regional formats, and RTL product content without breaking.

## Accessibility & Inclusion

- **Standard:** WCAG 2.1 Level AA across all interactive controls, forms, tables, and navigation.
- **Projector legibility:** Text and status contrast must remain readable on low-contrast meeting-room projectors (prefer AAA contrast on primary/secondary text over white surfaces).
- **Keyboard & target floor:** Full keyboard navigation with visible focus indicators (`:focus-visible`) and minimum 24x24px clickable targets (WCAG 2.5.8) on dense grid row actions.
- **Multilingual & RTL readiness:** UI copy in 11+ languages and product data supporting RTL scripts.
