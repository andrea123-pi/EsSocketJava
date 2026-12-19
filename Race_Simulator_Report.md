# Race Simulator
## Project report

**Author: Andrea Sportelli**

### 1. Overview

Race Simulator is a horse-racing game written in Java. Several players connect to the same server from different terminals, choose a horse and bet some virtual credits on it. When someone starts the race, everybody who is connected watches the same race.

I wrote it to practise TCP sockets, threads and communication between a server and many clients. The credits have no real value and there are no real payments.

### 2. Requirements

The server has to accept many clients at once, and the clients and the server talk over Java TCP sockets using a simple text protocol. Every player has a nickname and starts with 1,000 credits. There are five horses, each with its own odds and probability weight. A player can bet on a horse and ask for their balance. The race is shared, so its progress is sent to all connected clients and drawn in the terminal with ASCII progress bars. At the end the program shows the winner, pays the winning bets and prints a leaderboard.

### 3. Architecture

The program is made of two classes with a main method: `TCPServer` and `TCPClient`. The server listens on port 1234 and starts a `ClientHandler` thread for every connection, so it can serve several players together.

The server creates or finds the player's account (kept in memory), checks bets and updates balances, keeps the state of the shared race, runs the race and broadcasts its progress, and at the end finds the winner, settles the bets and publishes the leaderboard.

The client connects to `localhost:1234` or to another host, sends the player's commands and shows what the server answers: horses, balance, race progress, results and rankings. Incoming messages are read by a separate thread, so the client can receive live updates while the menu is open.

### 4. Network protocol

Messages are lines of text ending with a newline. The code uses `Socket`, `ServerSocket`, `BufferedReader` and `DataOutputStream`.

| Message | Meaning |
|---|---|
| `HORSES` | Ask for the horses and their odds |
| `BET|horseId|amount` | Bet an amount on a horse |
| `START` | Ask to start the shared race |
| `BALANCE` | Ask for the current balance |
| `RANK` | Ask for the leaderboard |
| `QUIT` | Close the connection |
| `LIVE|distance|positions` | Server to clients: current state of the race |
| `RESULT|horseId|horseName` | Server to clients: the winner |

### 5. Horses, odds and credits

The odds and the weights used by the simulation are example values; they have not been tested statistically.

| Horse | Odds | Weight |
|---|---:|---:|
| THUNDER | 2.20 | 30% |
| BLACK_FIRE | 3.00 | 24% |
| STORM | 4.00 | 19% |
| LIGHTNING | 5.50 | 16% |
| WILD_HORSE | 8.00 | 11% |

When a bet is accepted the stake is taken from the balance. If the horse wins, the player gets the stake multiplied by the odds, stake included: 100 credits at odds of 3.00 return 300. The payout code has to follow this rule.

### 6. How a race works

1. A client connects and the player chooses a nickname.
2. The player asks for the horse list and looks at the odds.
3. The player places a bet. The server checks the horse, the amount and the balance.
4. A client sends `START` and the server checks that a race can begin.
5. The server simulates the race and sends `LIVE` messages to all clients.
6. Each client redraws the race with ASCII bars.
7. The server announces the winner, settles the bets and sends the new balances or rankings.

### 7. Example session

The following is a sample session with two players. It is written by hand to show how the game should behave, it is not output from a real run, and the positions and the winner change from race to race.

**Server**
```text
$ java -cp out tcpserver.TCPServer
Server listening on port 1234...
```

**Client A**
```text
$ java -cp out tcpclient.TCPClient
Nickname: Andrea
Connected. Balance: 1000 credits
1. Show horses 2. Place bet 3. Start race
4. Balance 5. Leaderboard 0. Exit
> bet THUNDER 100
Bet accepted. Available balance: 900 credits.
```

**Client B**
```text
$ java -cp out tcpclient.TCPClient
Nickname: Player2
Connected. Balance: 1000 credits
> bet STORM 150
Bet accepted. Available balance: 850 credits.
```

Client A sends `START` and the server starts one race for everybody. A snapshot of the race on the clients:

```text
THUNDER        [################------] 72%
BLACK_FIRE     [############----------] 54%
STORM          [##################----] 83%
LIGHTNING      [###########-----------] 48%
WILD_HORSE     [##############--------] 63%
```

LIVE messages keep arriving, so both clients see the bars move. Here STORM finishes first and the server broadcasts `RESULT|3|STORM`. Player2 receives 600 credits (150 × 4.00) and ends with 1,450; Andrea loses his stake and stays at 900.

### 8. Limitations

The project is a demonstration and has several known problems.

- Accounts are kept in memory, so balances and rankings disappear when the server stops.
- Any player can start the race while the others are still choosing, because there is no ready-check or betting phase.
- Live updates can overwrite the text the user is typing.
- The distance shown and the internal progress scale are not consistent.
- Nothing proves that the odds and weights give the stated probabilities over many races.
- Disconnections, refunds, duplicate nicknames and concurrent access to player data have no rules and no tests.
- The server does not reject all invalid input yet: malformed commands, negative stakes, unknown horse IDs and bets after betting should be closed.

### 9. Possible improvements

1. Add game states: WAITING, BETTING, RUNNING and FINISHED.
2. Let the server, not a client, decide when betting ends and the race starts.
3. Avoid race conditions with synchronized account updates or one game manager.
4. Decide what happens on disconnect: keep the account, refund an unsettled bet or mark the player inactive.
5. Keep race distance, progress percentage and animation timing separate.
6. Calibrate odds and probabilities, or present the odds as fixed multipliers.
7. Redraw the terminal so updates do not overwrite the prompt.
8. Write tests for simultaneous bets, insufficient balance, invalid commands, disconnections and payouts.

### 10. Conclusion

Race Simulator lets several clients take part in the same horse race. The server handles connections, bets and results, and each client shows the game in the terminal. It covers the basics of client-server communication and threads. Disconnections, race synchronization and saving balances still need to be done.
