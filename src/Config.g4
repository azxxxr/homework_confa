grammar Config;

document
    : statement+ EOF
    ;

statement
    : declaration
    | value
    ;

declaration
    : GLOBAL name '=' value ';'
    ;

value
    : INTEGER                        # integerValue
    | STRING                         # stringValue
    | '[' value* ']'                 # arrayValue
    | '{' (entry (',' entry)* ','?)? '}' # dictionaryValue
    | '$' name '$'                   # referenceValue
    ;

entry
    : name '=>' value
    ;

name
    : NAME
    | GLOBAL
    ;

GLOBAL : 'global';
INTEGER : [+-]? [0-9]+;
STRING : '@"' ~["\r\n]* '"';
NAME : [_a-zA-Z] [_a-zA-Z0-9]*;

LINE_COMMENT : '||' ~[\r\n]* -> skip;
BLOCK_COMMENT : '(comment' .*? ')' -> skip;
WS : [ \t\r\n]+ -> skip;
