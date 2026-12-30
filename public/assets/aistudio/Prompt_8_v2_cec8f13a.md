# Prompt 8 (version 2, replaces the earlier Prompt 8)
Read DESIGN.md first. Stage 8: career scenarios. Stage 7 must already work. Do not guess; ask numbered questions first. Put this content in scenarios.json exactly. Do not invent content.

## Rules
- 25% chance each month of one scenario whose condition is met. Each happens once per career.
- Roll the outcome from the listed percentages, save it before showing it, and never reroll.
- Never show odds or effects before choosing. After choosing, show a short line describing what happened.
- ">fNN" schedules a follow-up 3-9 months later. It waits until its condition can apply and ignores the monthly 25%.
- Effects: E energy, H happiness, S school, R reputation, T coach trust, A harmony, V scout visibility, M money (rand, never below 0), F next match success %. Attribute words add progress (.2 = a fifth of a point). "injury" = minor injury rules. "trialA/B/C" = trial invite. T and A do nothing without a club.
- Conditions: any, noclub, club, job (15+), school (under 18).
- Format: id|condition|situation, then one line per choice: choice = percent effects / percent effects

## Scenarios
s01|noclub|A scout watching someone else notices you
Play your game=70 V+8/30 V+3
Show off=35 V+16/45 V-2,A-3/20 injury
Introduce yourself=40 V+10,>f01/60 H-3
Set up the other player=50 V+6,passing+.3/50 H+3
s02|noclub|An academy rejects you
Ask why=70 composure+.2,>f02/30 H-4
Try a rival=40 trialC/60 H-8
Train alone=80 determination+.4,E-10/20 injury
Take a break=60 H+8,E+20/40 H-4
s03|club|Your coach wants you in another position
Try it=50 T+6,decisions+.4/50 T+4,F-5
Refuse=35 T+2/65 T-8
Ask for a trial month=60 T+3,positioning+.3/40 T-3,>f03
s04|noclub|Your peers have joined academies; a late chance appears
Go now=50 trialC/50 E-10,H-5
Prepare first=60 first touch+.4/40 H-6
Ask your parents to help=50 trialB,M-100/50 H+2
s05|any|Boots or bus fare for a tournament?
Boots=70 H+5,M-100/30 M-100,injury
Bus fare=60 M-60,V+6/40 M-60
Borrow boots=50 V+4/30 F-5/20 A+3,V+4
Walk there=60 stamina+.3,E-15/40 E-25,F-8
s06|school|An exam clashes with a final
Exam=80 S+12,R-2/20 S+8,T-4
Final=40 R+6,V+8,S-15/60 S-15,H-6
Ask to write later=45 S+6,V+5/55 S-8,E-10
s07|club|A new signing in your position asks for help
Help him=60 A+6,leadership+.3,>f04/40 T+2
Keep quiet=60 F+5/40 A-6
Train together=70 work rate+.3,E-10/30 injury
s08|club|The coach blames you for a teammate's mistake
Stay calm=75 composure+.4/25 H-5
Argue=30 T+6/70 T-10
Speak privately=65 T+4,leadership+.2/35 T-3
Name the teammate=25 T+3,A-8/75 T-6,A-10
s09|school|Friends want you out the night before a match
Stay in=75 E+10,H-4/25 E+10,concentration+.3
Go out=50 H+10,E-20/30 H+8,E-20,T-6/20 injury
Go briefly=65 H+5,E-5/35 E-15,F-5
s10|any|You shoot up in height and feel off balance
Balance drills=70 balance+.4,E-10/30 E-10
Build strength=60 strength+.4/40 injury
Wait it out=60 F-5/40 H+3,jumping+.3
s11|any|A parent's new job may move your family
Support it=50 H-8,determination+.4/50 H+4,V+6
Ask to stay=45 H+5/55 H-6
Suggest a compromise=60 H+3,decisions+.3/40 E-15
s12|club|Your best friend is released
Stay in touch=70 H+4,>f05/30 E-5
Speak to the coach for him=20 T+3,A+6/80 T-4,A+4
Focus on yourself=60 concentration+.3/40 H-7
s13|any|An agent offers a big trial for a fee
Pay him=25 M-100,trialB/75 M-100,H-8
Check his story=70 decisions+.4/30 M-20,trialC
Walk away=85 decisions+.2/15 H-3
s14|club|The usual penalty taker is off
Take it=55 R+4,penalties+.4/45 H-6,composure+.2
Give it to a teammate=60 A+4/40 T-3
Let the coach decide=70 T+2/30 T+4,penalties+.3
s15|any|A clip of you goes viral
Enjoy it=50 R+8,H+5/50 R+6,F-6,>f06
Ignore it=70 concentration+.3,R+3/30 R+2
Post more=35 R+10,V+8/65 A-6,T-4
s16|any|A sore knee before a big week
Tell someone=75 E+10,T+2/25 T-3
Play through it=55 determination+.4/45 injury
Light training only=70 E+5/30 injury
s17|any|An older street player challenges you
Accept=45 flair+.5,R+2/40 H-4/15 injury
Decline=80 E+5/20 R-3
Ask him to teach you=50 dribbling+.4,>f07/50 H-2
s18|any|No lift to training
Walk=70 stamina+.3,E-15/30 E-25,injury
Skip=50 E+10,T-5/50 E+10
Ask a teammate's family=65 A+3/35 T-3
Pay for transport=85 M-40,T+2/15 M-40
s19|school|A teacher says football is a waste of time
Prove grades matter=70 S+8/30 S+3,H-4
Ignore her=60 determination+.3,S-5/40 S-10
Show her your plan=50 S+10,H+5/50 H-2
s20|any|A neighbour offers weekend coaching
Accept=65 passing+.4,E-15/35 passing+.2,injury,E-15
Once a month=80 passing+.2,E-5/20 H+2
Decline=70 H+4/30 E+5
s21|club|A teammate is being mocked
Defend him=70 A+5,leadership+.4,>f08/30 A-5,H-3
Tell the coach=60 T+3,A+2/40 A-7
Stay quiet=75 H-4/25 H-2
s22|club|The favourite keeps being picked over you
Train harder=60 work rate+.4,T+4,E-15/40 E-20
Confront the coach=30 T+10/70 T-10
Ask what to improve=75 T+4,decisions+.3/25 H-5
Look elsewhere=35 trialB,T-5/65 T-8
s23|any|Rain floods your pitch
Play anyway=70 balance+.4/30 injury
Juggle indoors=75 first touch+.3/25 H-2
Rest=85 E+15/15 H-4
s24|any|A younger kid asks you to coach him
Teach him=70 leadership+.3,H+4,>f09/30 E-10
One session=80 H+3/20 leadership+.3
Too busy=75 E+5/25 H-3
s25|noclub|A local coach offers your tournament entry fee
Accept=70 M+60,V+4/30 M+60,E-10
Offer to work it off=60 M+60,T+4,E-10/40 M+60,R+3
Refuse=70 determination+.3/30 H-4
s26|any|People laugh after you miss
Practise alone=75 shooting+.4,E-10/25 E-10,H-3
Laugh along=70 H+4,composure+.2/30 H-2
Snap back=25 A+2,aggression+.3/75 A-6,R-2
s27|any|A rival taunts you
Answer on the pitch=55 F+6,composure+.3/45 F-5
Ignore him=75 concentration+.3/25 H-3
Shove him=35 aggression+.3/65 R-5,T-6
s28|club|You are offered the armband
Take it=60 leadership+.6,A+3/40 H-5,F-5
Suggest another player=70 A+4/30 T-3
Decline=70 composure+.1/30 T-5
s29|club|Extra training or a family celebration?
Training=65 T+4,H-6/35 H-10,injury
Family=75 H+10,T-2/25 H+10,T-6
Both, briefly=55 H+6,T+2/45 E-20
s30|any|A place in an older tournament
Join=40 V+12,strength+.3/35 H-4/25 injury
Play one match=60 V+5/40 E-10
Stay with your age=80 H+2,F+3/20 V-2
s31|school|You are struggling in class
Get a tutor=75 M-80,S+14/25 M-80,S+6
Study with teammates=60 S+8,A+3/40 S+2,H+4
Leave it=80 S-10/20 S-4
s32|any|A shop offers boots for a photo
Accept=65 R+4,H+3/35 R+2,A-4
Ask for transport money too=30 M+100,R+3/70 H-3
Decline=80 concentration+.2/20 R-1
s33|club|A senior player offers advice
Listen=70 positioning+.4,E-5/30 decisions+.5,>f10
Ask for extra drills=60 marking+.4,E-15/40 injury
Head home=80 E+10/20 T-3
s34|club|The squad breaks curfew
Say no=75 T+5,A-5/25 T+5,A+3
Join=55 A+6/45 A+4,T-12
Talk them out of it=35 A+5,leadership+.6,T+6/65 A-6
s35|any|You feel burnt out
Take a break=70 E+25,H+10,T-3/30 E+25,F-6
Push on=40 determination+.5,H-8/60 H-15,injury
Talk to someone=80 H+12,composure+.2/20 H+5
Change your routine=65 E+10,H+6/35 E+5
s36|club|A bigger academy shows interest
Tell your coach=55 T+4,trialA/45 T+4
Keep it quiet=60 trialA/40 trialA,T-15
Ignore it=80 T+5/20 H-5
s37|any|Your sibling wants to play all weekend
Play=75 H+8,flair+.2/25 E-10
Make it training=60 passing+.3,H+4/40 H-3
Train alone=70 passing+.2,H-3/30 H-6
s38|club|You are benched for the first time
Ask what to fix=75 T+5,decisions+.3/25 T+1
Work silently=60 work rate+.3,T+3/40 H-5
Sulk=85 H-5,T-6/15 T+1
s39|any|A coach spots your weak foot
Do his drills=70 weak foot+.6,E-10/30 weak foot+.3,injury
Practise your own way=55 weak foot+.3/45 E-5
Not now=85 E+5/15 H-2
s40|job|Your boss wants extra shifts before a tournament
Work=70 M+200,E-25/30 M+200,F-8
Say no=70 E+5/30 M-100
Swap shifts=55 M+80,E-10/45 M-50
s41|any|Your boot splits in a final
Borrow a pair=60 F-5,composure+.3/40 A+4
Tape it up=50 R+3/30 F-10/20 injury
Ask to come off=60 T-4/40 H-8
s42|club|A small club wants you while your academy wants you to stay
Stay=65 T+8/35 T+3,H-4
Meet them=55 trialC,T-6/45 trialC
Ask your parents=75 decisions+.3,H+3/25 H-5
s43|club|Your club is in trouble and coaches leave
Stay loyal=55 A+6,R+3,T+8/45 H-8
Look around=45 trialB/55 T-8
Help out=70 leadership+.4,M-50/30 E-15,A+5
s44|noclub|A coach who rejected you returns
Hear him out=65 trialB/35 trialC
Ask what changed=60 trialB,composure+.2/40 H+4
Turn him down=70 determination+.5/30 H-6
s45|club|Hurt before a contract decision
Tell the physio=75 T+4,E+15/25 T-4,E+15
Hide it=45 T+5/55 injury,T-8
Ask the physio for a safe plan=60 F-5,T+3/40 injury

## Follow-ups (same format)
f01|any|The scout remembers you
Invite him to watch=60 trialB/40 V+5
Thank him=80 V+8/20 H+2
Ask for advice=70 decisions+.4/30 trialC
f02|any|You have worked on what the academy asked for
Return=55 trialB/45 H-6
Send a message first=60 trialC/40 H-3
Stay away=70 determination+.3/30 H-4
f03|club|Your trial month in the new position ends
Keep it=60 T+8,positioning+.4/40 F-4
Go back=55 T+2,F+4/45 T-6
Ask to play both=40 decisions+.6/60 T-3
f04|club|The new signing now competes for your place
Fight fairly=60 work rate+.4,T+4/40 T-6
Keep helping=65 A+6,T+5/35 H-5
Avoid him=50 F+4/50 A-6
f05|club|Your released friend invites you to his new team's game
Go=70 H+8/30 H+8,V+4
Send a message=80 H+3/20 H-2
Skip it=60 E+8/40 H-6
f06|any|The fame brings pressure before a big match
Embrace it=45 R+6,F+6/55 F-8
Stay off your phone=80 concentration+.4/20 H-2
Ask for advice=70 composure+.4/30 E+5
f07|any|The street player invites you to his team
Join for a game=60 flair+.5,V+4/25 H-3/15 injury
Keep learning=75 dribbling+.4,E-10/25 E-10
Say no=80 E+5/20 H-3
f08|club|The teammate you defended repays you
Accept his help=70 A+5,F+5/30 passing+.4
Meet his family=65 H+8/35 M+100
Say there is no debt=75 leadership+.3/25 A+2
f09|any|The kid's parent praises you to a club contact
Meet the contact=40 trialC/60 V+8
Thank them=80 R+5/20 H+4
Ask for paid lessons=50 M+150/50 R-2
f10|club|The senior player recommends you to the coach
Prove it=60 T+10/40 T-4,E-10
Stay humble=80 T+5,A+3/20 T+2
Ask to start=30 T+8/70 T-6

## Finish
Add the scenario screen and follow-up queue, version the save with a migration, and test that every choice's percentages total 100, conditions, once-only use, follow-ups and no rerolls. Update DESIGN.md. Say what you could not test.
