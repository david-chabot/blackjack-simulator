# Blackjack Simulator

A blackjack engine, basic-strategy chart generator, Hi-Lo card-counting simulator and
trainer, in plain Java 17 with no dependencies.

- **Play** at a table of 1-7 seats and have every decision checked against the chart and the
  count.
- **Chart**: basic strategy is calculated from the rules you pick (decks, S17/H17, DAS,
  surrender) by comparing the expected value of every play, not read from a fixed table.
- **Simulate** millions of rounds with basic-strategy players and card counters to see the
  edge, hourly win, swings and the bankroll a counter needs.

## Quick start

Needs a JDK 17+ and `make`.

```bash
make jar
java -jar blackjack.jar play
java -jar blackjack.jar chart
java -jar blackjack.jar sim
```

## Table rules

Every command takes the same rule options.

| Option | Meaning | Default |
|---|---|---|
| `--decks N` | Decks in the shoe, 1-8 | 6 |
| `--pen P` | Where the cut card sits: fraction of the shoe dealt before a shuffle | 0.75 |
| `--h17` | Dealer hits soft 17 | stands |
| `--no-das` | No double after split | allowed |
| `--no-surrender` | No late surrender | allowed |
| `--bj 6:5` | Blackjack payout | 3:2 |

Also fixed for now: split to four hands, split aces get one card each and cannot be resplit,
dealer peeks for blackjack.

## Play

```bash
java -jar blackjack.jar play --players 4 --decks 2 --pen 0.65
```

You take the first seat; the others play basic strategy. Keys: `h` hit, `s` stand, `d`
double, `p` split, `r` surrender, `c` check the count, `q` quit. A wrong play shows what the
chart says and what the mistake costs:

```
  Dealer    K♣ ??
> You       7♠ 3♠  (10)
  Bot 1     10♥ 2♠  (12)
Your play (h/s/d/r): d
  ✗ Chart says HIT (worth +0.03 a bet, DOUBLE is -0.01).
```

Type `c` at the bet prompt to test yourself on the running count.

## Chart

```bash
java -jar blackjack.jar chart --decks 1 --h17
```

Prints the hard, soft and pair tables for those rules (colour-coded in a terminal), followed
by the Hi-Lo count plays: the bet ramp, insurance at +3, the Illustrious 18 and the Fab 4
surrenders.

## Simulate

```bash
java -jar blackjack.jar sim --players 3 --counters 1 --spread 12 --rounds 5000000
```

```
6 decks, S17, DAS, late surrender, blackjack pays 3:2, 75% penetration
3 players, about 105 rounds an hour, $25 betting unit

Seat             Rounds  Avg bet      Edge    Win/hour  Swing/hour
Counter 1     5,000,000     2.07    +1.07%      +58.40      978.88
Basic 1       5,000,000     1.00    -0.36%       -9.32      292.24
Basic 2       5,000,000     1.00    -0.38%       -9.98      292.18

Counter 1: bankroll for a 5% risk of ruin is about $24,576 (983 units); for 1%, $37,779.
```

Extra options: `--counters K`, `--spread N` (counter's top bet in units), `--unit D`
(dollars per unit), `--seed S`.

## How it works

| File | Role |
|---|---|
| `Table` | Deals rounds, enforces the rules, settles bets |
| `Shoe` | Decks, shuffle, cut card |
| `EvCalculator`, `StrategyChart` | Expected value of each play, and the chart built from it |
| `HiLoCount`, `CountingPlayer` | Running/true count, bet ramp, index plays |
| `BasicPlayer` | Flat-betting basic-strategy bot |
| `Simulator` | Bulk runs and the results report |
| `Trainer` | The interactive game |

`PlayerStrategy` is the interface between the table and whoever is playing a seat, so a new
bot or a graphical front end only needs to implement that.

## Accuracy

The generated 6-deck chart is tested cell for cell against the standard published card, and
the simulated house edge (about 0.36% for the default rules) matches published figures.

The chart maths removes the cards on the table from the shoe but then draws with replacement.
That is accurate for shoe games; in 1- and 2-deck games a few knife-edge cells (7,7 vs 10 in
single deck, for example) can differ from exact composition-dependent tables. The count index
numbers are the standard multi-deck ones.

## Tests

```bash
make test
```
