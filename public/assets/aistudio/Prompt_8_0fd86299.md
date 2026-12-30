# Prompt 8
Read DESIGN.md first. Stage 8: career scenarios. Stage 7 must already work. Do not guess; ask numbered questions first. Put these in scenarios.json exactly. Do not invent scenarios.

## Rules
- 25% chance per month of one scenario whose condition is met. Each happens once per career. Save the choice before showing the result.
- Do not show effects before choosing.
- Codes: E energy, H happiness, S school, R reputation, T coach trust, A harmony, V visibility, M money (rand), F next match success %. Other words are attribute progress (0.2 = a fifth of a point). "50%:" means a random outcome. "injury" uses the minor injury rules. "trial C/B/A" gives an invite.
- Condition: any, noclub, club, job15 (15+), school (under 18).
- Format: id|condition|text|choice A > effects|choice B > effects

s01|noclub|A scout came to watch someone else, but noticed you.|Play your game > V+8|Show off > 50%: V+15; else V-3, A-3
s02|noclub|You're rated locally but an academy rejects you.|Ask why > composure+.2, H-3|Try a rival > 50%: trial C; else H-8
s03|club|The coach wants you in another position.|Try it > T+6, decisions+.3, F-5|Refuse > T-6, H+2
s04|noclub|Your peers have joined academies. A late chance appears.|Take it > trial C, E-10|Keep training first > first touch+.3
s05|any|New boots or bus fare to a tournament?|Boots > M-100, H+5|Bus fare > M-60, V+6
s06|school|An exam clashes with a final.|Exam > S+12, R-2|Final > S-15, R+4, V+5
s07|club|A new signing in your position asks for help.|Help him > A+6, leadership+.3, T+2|Keep your secrets > A-5, F+5
s08|club|The coach blames you for a teammate's mistake.|Stay calm > composure+.4|Argue > 40%: T+5; else T-10
s09|school|Friends want you out the night before a match.|Stay in > E+10, H-4|Go out > H+10, E-20
s10|any|You've shot up in height. Your balance feels off.|Work on it > balance+.3, E-10|Wait it out > F-5, strength+.2
s11|any|A parent's new job may move your family.|Support the move > H-8, determination+.4|Ask to stay > H+3, T-2
s12|club|You're kept but your best friend is released.|Stay in touch > H+4, E-5|Focus on yourself > concentration+.3, H-5
s13|any|An agent promises a big trial.|Pay him > 30%: M-100, trial B; else M-100, H-8|Walk away > decisions+.3
s14|club|The penalty taker is off. Do you step up?|Take it > 60%: R+4, penalties+.4; else H-6, composure+.2|Pass it on > A+2
s15|any|A clip of you goes viral.|Enjoy it > R+8, H+5, F-5|Ignore it > concentration+.3, R+3
s16|any|You wake with a sore knee before a big week.|Tell someone > E+10, T+2|Play through it > 40%: injury; else determination+.4
s17|any|An older street player challenges you.|Accept > 50%: flair+.5, R+2; else H-4|Decline > E+5
s18|any|Your parents can't get you to training.|Walk there > E-15, stamina+.3|Skip it > E+10, T-5
s19|school|A teacher says football is a waste of time.|Prove grades matter > S+8|Ignore her > determination+.3, S-5
s20|any|A neighbour offers to train you on weekends.|Accept > E-15, passing+.4|Decline > H+4
s21|club|A teammate is being mocked.|Stand up for him > A+5, leadership+.4|Stay quiet > H-4
s22|club|The academy's favourite keeps getting picked over you.|Train harder > E-15, work rate+.4|Confront the coach > 35%: T+10; else T-10
s23|any|Heavy rain floods your usual pitch.|Play anyway > balance+.3, 15%: injury|Juggle indoors > first touch+.2
s24|any|A younger kid asks you to coach him.|Teach him > leadership+.3, H+4|Too busy > E+5
s25|noclub|A local coach offers to pay your tournament entry.|Accept > M+60, T+3, E-5|Refuse > determination+.3
s26|any|You miss a sitter and people laugh.|Practise alone > E-10, shooting+.4|Laugh it off > H+4, composure+.2
s27|any|A rival scores past you and taunts you.|Respond with football > F+5, composure+.2|Shove him > R-4, aggression+.3
s28|club|The coach offers you the armband for a match.|Take it > leadership+.6, A+3|Decline > composure+.1
s29|club|Extra training or a family celebration?|Training > T+4, H-6|Family > H+10, T-2
s30|any|You're offered a place in an older age tournament.|Join > 50%: V+10, strength+.3; else injury|Stay > H+2
s31|school|You've been struggling in class.|Get help > S+12, E-10|Leave it > S-10
s32|any|A sports shop offers free boots for a photo.|Accept > R+4, H+3|Decline > concentration+.2
s33|club|A senior player offers advice after training.|Listen > positioning+.4, E-5|Head home > E+10
s34|club|The squad breaks a curfew and asks you to join.|Say no > T+5, A-5|Join > A+6, 40%: T-12
s35|any|You feel burnt out.|Take a break > E+25, H+10, T-3|Push on > determination+.4, H-10
s36|club|A bigger academy shows interest.|Tell your coach > T+4, 40%: trial A|Keep it quiet > trial A, 30%: T-15
s37|any|Your sibling wants to play with you all weekend.|Play > H+8, flair+.2|Train alone > passing+.2, H-3
s38|club|You're benched for the first time.|Ask what to fix > T+5, decisions+.2|Sulk > H-5, T-5
s39|any|A coach from another town spots your weak foot.|Do his drills > weak foot+.6, E-10|Not now > E+5
s40|job15|Your boss asks for extra shifts before a tournament.|Work > M+200, E-25|Say no > 25%: M-100; else E+5
s41|any|A final: your boot splits at half time.|Borrow a pair > F-5, composure+.3|Tape it up > 50%: R+3; else F-10
s42|club|A small club offers to sign you later; your academy wants you to stay.|Stay > T+8|Meet them > trial C, T-6
s43|club|The club is in trouble and coaches are leaving.|Stay loyal > A+6, R+3|Look around > 50%: trial B
s44|noclub|A coach who once rejected you returns.|Hear him out > trial B|Turn him down > determination+.5
s45|club|Before your contract decision, you're hurt in training.|Tell the physio > T+4, E+15|Hide it > 45%: injury; else T+3

## Finish
Add the scenario screen, save it with a version migration, and test conditions, once-only use and no rerolls. Update DESIGN.md. Say what you could not test.
