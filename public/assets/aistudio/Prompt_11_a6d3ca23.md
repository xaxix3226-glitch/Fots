# Prompt 11
Read DESIGN.md first. Add hometowns and a club wheel. Do not guess or invent content; ask numbered questions first. Keep other features working.

## Hometown
After Country, add "Hometown" (tap to choose, required). Changing country clears it.
South Africa: Johannesburg, Cape Town, Durban, Pretoria, Gqeberha, Bloemfontein
England: London, Manchester, Liverpool, Birmingham, Newcastle, Leeds
Spain: Madrid, Barcelona, Valencia, Seville, Bilbao
Germany: Berlin, Munich, Hamburg, Cologne, Dortmund
France: Paris, Marseille, Lyon, Lille, Nantes
Italy: Rome, Milan, Turin, Naples, Florence
Brazil: Sao Paulo, Rio de Janeiro, Belo Horizonte, Porto Alegre, Salvador
Argentina: Buenos Aires, Rosario, Cordoba, La Plata, Mendoza
Portugal: Lisbon, Porto, Braga, Coimbra, Faro
Netherlands: Amsterdam, Rotterdam, Eindhoven, Utrecht, Groningen
Nigeria: Lagos, Abuja, Kano, Enugu, Port Harcourt
Ghana: Accra, Kumasi, Takoradi, Tamale, Cape Coast

## England clubs (names only, no badges). "Name (City)" means the club is local to that hometown.
HIGH, Premier League, strength A:
Arsenal (London), Aston Villa (Birmingham), Bournemouth, Brentford (London), Brighton, Chelsea (London), Coventry City (Birmingham), Crystal Palace (London), Everton (Liverpool), Fulham (London), Hull City, Ipswich Town, Leeds United (Leeds), Liverpool (Liverpool), Manchester City (Manchester), Manchester United (Manchester), Newcastle United (Newcastle), Nottingham Forest, Sunderland (Newcastle), Tottenham Hotspur (London)
MID group 1, Championship, strength B:
Birmingham City (Birmingham), Blackburn Rovers, Bolton Wanderers (Manchester), Bristol City, Burnley, Cardiff City, Charlton Athletic (London), Derby County, Lincoln City, Middlesbrough, Millwall (London), Norwich City, Portsmouth, Preston North End, Queens Park Rangers (London), Sheffield United, Southampton, Stoke City, Swansea City, Watford, West Bromwich Albion (Birmingham), West Ham United (London), Wolverhampton Wanderers (Birmingham), Wrexham
MID group 2, League One, strength B minus 0.5:
AFC Wimbledon (London), Barnsley (Leeds), Blackpool, Bradford City (Leeds), Bromley (London), Burton Albion, Cambridge United, Doncaster Rovers, Huddersfield Town (Leeds), Leicester City, Leyton Orient (London), Luton Town, Mansfield Town, Milton Keynes Dons, Notts County, Oxford United, Peterborough United, Plymouth Argyle, Reading, Sheffield Wednesday, Stevenage, Stockport County (Manchester), Wigan Athletic (Manchester), Wycombe Wanderers
Keep the current English C clubs. Replace the fictional English A and B clubs. Old saves keep their current club.
Other countries keep their current clubs, none tagged local.

## Club wheel (after the first wheel is accepted)
- HIGH: all HIGH clubs of that country. MID: England picks group 1 (65%) or group 2 (35%); other countries use their B clubs.
- Draw up to 8 different clubs from that pool; local clubs have weight 4, others 1. Show them as slices sized by weight, then pick by those same weights.
- One spin, no respin. Save the 8 clubs and result BEFORE animating. Resume correctly after closing.
- Upright, readable labels with a legend. Dark navy and teal.
- HOME_TEAM: no spin. Club is "{Hometown} " + random Rovers, United, Athletic or Youth, strength C, treated as the player's own C club everywhere.
- NONE: no spin, no club.

## Also
Use the chosen club for academy, league matches, trials and scouting. Every club list that used the old English clubs uses the new ones. Old saves get a random hometown.
Version the save with a migration. Test odds, local weighting, no rerolls and resume. Update DESIGN.md. Say what you could not test.
