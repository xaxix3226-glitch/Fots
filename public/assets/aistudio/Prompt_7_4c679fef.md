# Prompt 7
Read DESIGN.md first. Stage 7: scouting, trials, academy and first pro contract. Stage 6 must already work. Do not guess; ask numbered questions first if anything is unclear. Use this content exactly in JSON assets.

## Clubs (fictional). Format: nation: name(strength tier A high, B mid, C local)
South Africa: Table Bay FC A, Highveld United A, Coastal Stars B, Karoo Rovers B, Soweto Lions C, Mango Park FC C
England: Kingsbridge A, Northgate City A, Millford B, Ashby Town B, Elm Park C, Harbour Athletic C
Spain: Real Alcora A, Atletico Verano A, CD Robledo B, UD Marisma B, CF Olivar C, Deportivo Sierra C
Germany: Eisenstadt A, Nordhafen A, Waldberg B, SV Lindau B, TSV Brunnen C, FC Talheim C
France: Olympique Lumen A, AS Rivage A, FC Montclair B, Stade Verdier B, US Coteaux C, AC Fontaine C
Italy: Aurelia A, Porto Nero A, Virtus Colle B, Lago Calcio B, Borgo FC C, Pineta C
Brazil: Serra Azul A, Porto Sol A, Vila Nova Praia B, Rio Verde B, Bairro Alto C, Uniao Campo C
Argentina: Pampa Central A, Puerto Plata Azul A, Sierra Norte B, Los Ceibos B, Barrio Sur C, Estacion FC C
At career start assign a club matching academyTier: HIGH=A, MID=B, HOME_TEAM=C, NONE=no club.

## Scouting (visibility 0-100, hidden)
Visibility falls 2 in a month with no match. Each tournament match: scout chance = visibility/200, plus 3% random; street match: visibility/600. Scout Magnet x1.5.
Scout origin: own nation 80%, neighbouring 15%, far 5% (tournaments only). Neighbours: England-France-Germany-Spain-Italy are neighbours of each other; Brazil-Argentina; South Africa has none (use far).
Scout judges: average of the position archetype key attributes + (last form rating - 6) + reputation/20, plus random -2 to +2. Needed: C = 3+(age-12)*1.1, B = that+1.5, A = that+3. Pass gives a trial invite valid 2 months.
Under 18, foreign clubs cannot sign the player: show "We'll keep watching you" and recheck at 18.
If age 15, no club and no invite yet: give one open trial at a C club.

## Trials and Opportunities
"Opportunities" screen lists 0-3 open trials monthly: club, month, cost R0-R100, age group. Available with or without a club.
A trial is 3 days: two matches and one challenge, using stage 6 rules. Offer if average rating >= C 6.3, B 6.8, A 7.3. Rejection gives one reason from the weakest key attribute: "Your {attribute} needs work." Same club can be retried after 6 months.

## Academy
Age groups: U13 (12), U15 (13-14), U16 (15), U19 (16-19).
Monthly training from the club adds 4 free slots of the position's main groups at Normal, using MID 1.25 or HIGH 1.5 (C uses 1.0).
4 league matches a month replace street matches if chosen by the coach. Selection score = key attribute average + trust/20 + form bonus (-1,0,1,2) - 2 if red energy. Squad rival strength = club level + random -1 to +2. Start if score >= rival, else 30% short cameo.
Coach trust 0-100, starts 50. Rating 7+ +3, under 5.5 -3, skipped training (all Rest) -5. Injured -2 monthly, returns +3 monthly when fit. Each new age group has a new coach; 10% yearly coach change; new coach trust 40 + reputation/5.
Teammate harmony 0-100, starts 50; Friends slots +2, big successes +1.
Coach may rest a red-energy player.
Review every June: trust under 30 gives a warning; under 30 at the next review releases the player.
Player may switch academy only in June with an offer, with a "Parents agreed" confirmation.

## First pro contract
From minimum age (England 17, all others 16; these are game rules, not legal advice) offer if key average >= level needed above +1 and trust >= 55. At 15 a club may give a written promise, honoured if the player is not released and trust >= 45.
Wages per month: C R3000, B R12000, A R40000. Buttons: Accept, Ask for more (50%: +15%; else unchanged; 10% offer withdrawn), Wait.
At 20 without a contract: released from the academy.
On signing show "Version 1 complete" with a career summary, and let the player keep viewing it.

## Finish
Save everything with a version migration. Test scouting odds, trials, selection, review and contract ages. Update DESIGN.md. Say what you could not test.
