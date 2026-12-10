//! Lorelog's text. A program is rules, each ending in a full stop; a query is `?-` and a body. `%` starts a comment.
//!
//! ```text
//! % a war fought over a debt: the war's cause is a default
//! debt_war(W, L, B) :- event(W, "polity.war", _), cause(W, D), event(D, "economy.defaulted", _),
//!                      role(W, 3, L), role(W, 4, B).
//! ?- debt_war(W, L, B), not role(W, 3, 7).
//! ```
//!
//! Terms are variables (a capital first letter), `_`, whole numbers and strings in double quotes (a kind's name,
//! resolved to its number against the schema when the program is evaluated).

use std::fmt;

#[derive(Clone, Debug, PartialEq, Eq, Hash)]
pub enum Term {
    Var(String),
    Any,
    Int(i64),
    Str(String),
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Atom {
    pub pred: String,
    pub args: Vec<Term>,
    pub negated: bool,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Rule {
    pub head: Atom,
    pub body: Vec<Atom>,
}

#[derive(Clone, Debug, PartialEq, Eq, Default)]
pub struct Program {
    pub rules: Vec<Rule>,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct ParseError {
    pub at: usize,
    pub what: &'static str,
}

impl fmt::Display for ParseError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "at byte {}: {}", self.at, self.what)
    }
}

struct Lexer<'a> {
    s: &'a [u8],
    i: usize,
}

impl<'a> Lexer<'a> {
    fn err<T>(&self, what: &'static str) -> Result<T, ParseError> {
        Err(ParseError { at: self.i, what })
    }

    fn skip(&mut self) {
        loop {
            while self.i < self.s.len() && self.s[self.i].is_ascii_whitespace() {
                self.i += 1;
            }
            if self.i < self.s.len() && self.s[self.i] == b'%' {
                while self.i < self.s.len() && self.s[self.i] != b'\n' {
                    self.i += 1;
                }
            } else {
                return;
            }
        }
    }

    fn peek(&mut self) -> Option<u8> {
        self.skip();
        self.s.get(self.i).copied()
    }

    fn eat(&mut self, tok: &str) -> bool {
        self.skip();
        if self.s[self.i..].starts_with(tok.as_bytes()) {
            self.i += tok.len();
            true
        } else {
            false
        }
    }

    fn expect(&mut self, tok: &'static str) -> Result<(), ParseError> {
        if self.eat(tok) { Ok(()) } else { self.err(tok) }
    }

    fn word(&mut self) -> Result<String, ParseError> {
        self.skip();
        let start = self.i;
        while self.i < self.s.len() && (self.s[self.i].is_ascii_alphanumeric() || self.s[self.i] == b'_') {
            self.i += 1;
        }
        if start == self.i {
            return self.err("a name");
        }
        Ok(String::from_utf8_lossy(&self.s[start..self.i]).into_owned())
    }

    fn term(&mut self) -> Result<Term, ParseError> {
        match self.peek() {
            Some(b'"') => {
                self.i += 1;
                let start = self.i;
                while self.i < self.s.len() && self.s[self.i] != b'"' {
                    self.i += 1;
                }
                if self.i >= self.s.len() {
                    return self.err("a closing quote");
                }
                let text = String::from_utf8_lossy(&self.s[start..self.i]).into_owned();
                self.i += 1;
                Ok(Term::Str(text))
            }
            Some(c) if c == b'-' || c.is_ascii_digit() => {
                let start = self.i;
                self.i += 1;
                while self.i < self.s.len() && self.s[self.i].is_ascii_digit() {
                    self.i += 1;
                }
                std::str::from_utf8(&self.s[start..self.i]).ok().and_then(|t| t.parse().ok()).map(Term::Int).map_or_else(|| self.err("a number"), Ok)
            }
            _ => {
                let w = self.word()?;
                Ok(if w == "_" {
                    Term::Any
                } else if w.as_bytes()[0].is_ascii_uppercase() || w.starts_with('_') {
                    Term::Var(w)
                } else {
                    return self.err("a variable, a number or a string");
                })
            }
        }
    }

    fn atom(&mut self) -> Result<Atom, ParseError> {
        let negated = self.eat("not ");
        let pred = self.word()?;
        if !pred.as_bytes()[0].is_ascii_lowercase() {
            return self.err("a predicate starts with a small letter");
        }
        self.expect("(")?;
        let mut args = Vec::new();
        if !self.eat(")") {
            loop {
                args.push(self.term()?);
                if self.eat(")") {
                    break;
                }
                self.expect(",")?;
            }
        }
        Ok(Atom { pred, args, negated })
    }

    fn body(&mut self) -> Result<Vec<Atom>, ParseError> {
        let mut body = vec![self.atom()?];
        while self.eat(",") {
            body.push(self.atom()?);
        }
        self.expect(".")?;
        Ok(body)
    }
}

/// Parses a program of rules.
pub fn program(text: &str) -> Result<Program, ParseError> {
    let mut lx = Lexer { s: text.as_bytes(), i: 0 };
    let mut rules = Vec::new();
    while lx.peek().is_some() {
        let head = lx.atom()?;
        if head.negated || head.args.iter().any(|t| matches!(t, Term::Any)) {
            return lx.err("a head with no `not` and no `_`");
        }
        let body = if lx.eat(".") {
            vec![]
        } else {
            lx.expect(":-")?;
            lx.body()?
        };
        rules.push(Rule { head, body });
    }
    Ok(Program { rules })
}

/// Parses a query: `?- atom, atom.`
pub fn query(text: &str) -> Result<Vec<Atom>, ParseError> {
    let mut lx = Lexer { s: text.as_bytes(), i: 0 };
    lx.expect("?-")?;
    let body = lx.body()?;
    if lx.peek().is_some() {
        return lx.err("the end of the query");
    }
    Ok(body)
}
