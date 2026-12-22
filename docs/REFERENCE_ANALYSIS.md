# Reference Analysis

Reference: the public site of an Indian pre-owned luxury car dealer (bigboytoyz.com), studied on 2026-12-21 with a headless browser. We studied three pages: the home page, `/collection` (the listing page) and one car detail page. This document records structure and behaviour only. We copy no branding, copy or photos.

## 1. What kind of site it is

It is a **single-dealer retailer**, not a multi-seller marketplace. One company owns all the stock, shows it across 4 showrooms, and sells it through phone, WhatsApp and call-back leads. Buyers never contact a seller directly; every enquiry goes to the dealer's sales team. That matches the course proposal (a used car retailer with customers, sales agents and admins).

## 2. Information architecture

- **Header**: logo, a search box ("Search by model / brand / body type"; the placeholder cycles), and an "Explore by" row of quick filters: Price, Brand, Category, Fuel, Year, KM Driven.
- **Off-canvas menu**: collections (All, Demo Cars, Electric Cars, …), ancillary services (servicing, detailing, sell your car), company pages.
- **Home**: an "All Collections" grid with the same sort control, then marketing blocks (showrooms, services).
- **Listing page** (`/collection`): breadcrumb, hero heading, a "Total N Results Found" count, a filter button that opens a drawer, a sort menu, a card grid, and a **Load More** button (no numbered pages).
- **Detail page**: gallery, headline block, CTAs, a "Car Summary" key/value list, accordion "Full Specification" sections, Related Cars, a finance/EMI block, Compare Cars, showrooms.
- **Footer**: showrooms with addresses, phone numbers, links by brand and by body style (SEO landing pages such as `/buy-used-bmw-cars`, `/category/suv`), and legal links.

## 3. Listing card fields

| Field | Example (shape only) |
|---|---|
| Registration year, or "Unregistered" | `Reg.Year : 2021` |
| Title (make + model + variant, free text) | `<Make> <Model> <Variant>` |
| Price in INR, Indian digit grouping, or "Call for Price" | `₹ 49,99,000` |
| Badge | `DEMO CAR`, `NEW CAR`, `Booked` overlay |
| Photo carousel with counter | `01 / 05`, prev/next buttons |
| Kilometres driven | `16200 km` |
| Fuel | Petrol / Diesel / Hybrid / Electric |
| Registration state | `Gujarat (GJ)` or `Unreg` |
| CTAs | "Request a call back", WhatsApp deep link with the car name prefilled |

The whole card links to the detail page. When a car has no photos, the card shows a placeholder image.

## 4. Filters (drawer)

| Filter | Control | Values |
|---|---|---|
| Registration Year | single-choice chips | 2000–2010, 2011–2020, 2021–2026, All |
| Registration State | select | All Indian states and union territories |
| Kms Driven | chips | Brand New, 0–10k, 10–25k, 25–50k, 50k+ |
| Fuel Type | chips | Petrol, Diesel, Hybrid, Electric |
| Price Range | chips | < 50L, 50L–1Cr, 1Cr–1.5Cr, 1.5Cr+ |
| Vehicle type (body) | icon tiles | Bike, Convertible, Coupe, Hatchback, MUV-MPV, Sedan, Sports, SUV |
| Brands | select | All brands in stock |
| Demo / New | toggle | — |
| Reset | button | clears every filter |

Collections such as Demo Cars and Electric Cars are presets of these filters (for example `/collection?demo=1`).

**Sort**: Recommended (default), Recently Added, Price high→low, Price low→high.

**Search**: one free-text box that matches make, model and body type.

**Pagination**: "Load More" appends the next page to the grid.

## 5. Detail page

1. **Gallery**: Exterior / Interior tabs, carousel, "Download Photos".
2. **Headline**: breadcrumb, registration year, an "EMI starts @ ₹X" teaser, title, price, km, fuel, registration state.
3. **CTAs**: Reserve Your Car, EMI Calculator, Compare Car, Request A Call (a modal asking for name*, email*, phone*, message).
4. **Car Summary** (key/value): manufacturing year, registration year, engine, transmission, ownership (1st/2nd…), fuel, kms, exterior colour, interior colour, peak torque, peak power, doors, drive (RWD/AWD…), seating capacity, warranty validity.
5. **Full Specification** (accordions, mostly "N/A" in practice): Overview, Engine & Transmission, Hybrid System, Performance & Efficiency, Exterior Equipment, Interior Equipment, Seats & Upholstery, Entertainment, Safety, Suspension/Brakes/Wheels, Dimensions, Warranty & Service.
6. **Related Cars**: three cards in the same format as the listing.
7. **Finance block**: an EMI calculator with three sliders (loan amount, interest rate, tenure) that shows the monthly payment.
8. **Compare Cars**: pick another car and compare the two side by side.

Unlike a marketplace, the page shows **no VIN and no individual seller**. The dealer itself is the contact.

## 6. UX patterns worth matching

- Prices in Indian grouping (`₹ 1,49,00,000`), with "Call for Price" when no price is set.
- Badges for demo, new and booked cars.
- A filter drawer on every screen size, with chip-style options.
- The result count in the heading.
- Load More instead of numbered pages.
- A contact action on every card: the lead CTA is the main conversion, not checkout.

## 7. Out of scope by nature

Watches, number plates, realty, servicing, detailing, the mobile apps, and WhatsApp (a third-party service).
