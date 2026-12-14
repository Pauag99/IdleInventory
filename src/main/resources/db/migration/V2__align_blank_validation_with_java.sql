-- Match Java String.isBlank independently of the database or column collation.
-- Non-breaking spaces are intentionally not removed, matching Character.isWhitespace.
ALTER TABLE adventurers DROP CONSTRAINT adventurers_name_not_blank;
ALTER TABLE adventurers ADD CONSTRAINT adventurers_name_not_blank CHECK (
    length(translate(name,
        U&'\0009\000A\000B\000C\000D\001C\001D\001E\001F\0020\1680\2000\2001\2002\2003\2004\2005\2006\2008\2009\200A\2028\2029\205F\3000',
        '')) > 0
);

ALTER TABLE material_stocks DROP CONSTRAINT material_stocks_code_not_blank;
ALTER TABLE material_stocks ADD CONSTRAINT material_stocks_code_not_blank CHECK (
    length(translate(material_code,
        U&'\0009\000A\000B\000C\000D\001C\001D\001E\001F\0020\1680\2000\2001\2002\2003\2004\2005\2006\2008\2009\200A\2028\2029\205F\3000',
        '')) > 0
);
