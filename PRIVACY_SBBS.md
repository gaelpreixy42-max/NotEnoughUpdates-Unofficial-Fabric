# Privacy

What SkyBlock Better Safari (SBBS) sends, to whom, why and for how long. Applies from
version 1.3.0 (the chat is new in it; the rest is as in 1.2.2).

The mod's own server is run by **GaelPreixy**, the creator of SBBS, at
`sbbs-online.gaelpreixy.workers.dev`, hosted by Cloudflare. Its whole code is in the
[`server`](server) folder.

## Online counter (on by default)

| | |
| --- | --- |
| Sent | A random number made once and kept in `config/sbbs-id.txt`, and the mod's version |
| Not sent | No player name, account identifier or anything about your game |
| When | Only on Hypixel: every two minutes, when the options screen opens, and when you leave |
| Why | To show how many players are online with the mod, and which versions are in use |
| Kept | Until you leave; after a crash or lost connection, about 5 minutes (11 minutes for 1.2.1) |
| Basis | The creator's legitimate interest in knowing how the mod is used |

Turn it off with **Online counter** in the Display tab. Deleting `config/sbbs-id.txt` makes
a new number. Version 1.2.1 sends a number made anew at each launch.

## Share armor with party (off by default)

Nothing here happens unless you turn it on, and then only in the Safari, in a party, with
someone else there who runs the mod.

| | |
| --- | --- |
| Sent | Your account identifier (UUID); what your armor looks like (item type, dye, head skin, trim, glint, SkyBlock item type and skin id); the UUIDs of the party members whose armor is asked for |
| Not sent | Your player name, item names, enchantments, identifiers of your pieces |
| Why | So that party members can see each other's cosmetic armor |
| Kept | Armor: 15 minutes, or removed when you turn the option off while playing. Sign-in (your UUID and a temporary token): 6 hours. The UUIDs you ask about: not kept |
| Basis | Your consent, given by turning the option on |

To show that it is really you, the mod signs in with the certificate Mojang gives your game
for chat signing: your UUID, the public key, Mojang's signature of it and a line signed with
it. The server checks them and does not keep them. The private key and your account token
never leave your computer.

Another player using this option could ask for your armor by your UUID, though the mod only
asks about its own party.

Expired entries are erased the next time the server receives a request.

## SBBS chat (off until you join)

A chat for the players who use the mod, apart from Hypixel's. Nothing here happens unless
you join it, from the card shown the first time you open the chat, or with **Join the chat**
in the Chat tab of the options. **Leave** there, or turning the option off, stops it.

| | |
| --- | --- |
| Sent | Your account identifier (UUID), proven the same way as for the armor, your Minecraft name, and every line you write in the chat |
| Not sent | Commands you type in the chat, such as `/p` or `/msg`: they go to the game only, as if typed in its own chat |
| Seen by | The server, and every player in the chat: your name, the tag you are given and what you wrote |
| Why | So that the mod's players can talk to each other |
| Kept | Lines: the last 200, and no more than 6 hours. Names seen: 30 days, so that the creator can give a tag or ban a player. Bans: until lifted. The sign-in: 6 hours |
| Basis | Your consent, given by joining |

The server asks Mojang (`api.minecraftservices.com`) for the name that goes with your UUID, so
that a line cannot be written under someone else's name. If Mojang does not answer, it uses
the name your game gives, except the creator's.

The creator reads the chat to moderate it (a private dashboard shows the lines, who is in the
chat and the party finder) and can delete lines and ban players. Nothing else is shown there: the
mod does not send its players' settings.

Lines already sent cannot be taken back by the mod, and any player in the chat can read and
copy them, so do not write anything you would not say in public. Tags (`USER` by default,
`OWNER` for the creator) are given by the server. The creator can ban a player from the chat,
and anyone can mute a player for themselves with `/sbbs chat mute <name>`.

## Party finder (shared part: needs the chat and the option)

The party finder's shared part uses the chat's connection, so everything above applies to it
too, and it needs the **Party finder** option (Party tab) as well as joining the chat.

| | |
| --- | --- |
| Sent | The Safari adverts your game sees in your lobby's chat at the entrance (Torrhus Canyon): only the advertiser's name and the number of seats. If you list a party: its goal, a note of up to 60 characters, and the seats left, under your chat name. If you ask to join a party: that you did |
| Not sent | The rest of the lobby's chat, anything said in a party or private message |
| Seen by | Other players in the chat who turned the party finder on |
| Kept | Adverts: 2 minutes, or until a player of the mod invites their author. Listed parties: until you remove them, leave the chat or the game, or 10 minutes without an update |
| Basis | Your consent, given by joining the chat and turning the option on |

The advertiser is a Hypixel player who wrote the advert in public chat and may not use the mod.
A player who clicks Ask on a listed party is invited by its leader (automatically, unless the leader turned that off) and accepts the invitation for themselves; nobody else can trigger an invitation. Asking tells the leader, who
invites you in the game themselves.

## IP addresses

As with any website, your IP address reaches the server that answers you. The server's code
does not read or store it. Cloudflare, which hosts it, processes it to deliver and protect
the service, under [its own privacy policy](https://www.cloudflare.com/privacypolicy/), and
may do so outside your country.

## Other services the mod contacts

- `api.hypixel.net`, for bazaar prices (turn off **Track shard value** in the Profit tab).
- `api.github.com`, once per launch, to look for a newer version (can be turned off in the
  Alerts tab).

Nothing about you is added to those requests.

## Your rights

You can ask what is held about you, ask for it to be erased, or object, by
[opening an issue](https://github.com/gaelpreixy42-max/.SkyBlock-Better-Safari/issues).
Issues are public, so do not write personal information in one. Turning the options off
stops the sending at once. The online counter holds nothing that says who you are. If you
are in the European Union you may also complain to your data protection authority.
