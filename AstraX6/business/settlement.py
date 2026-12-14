"""Record an aggregate payout from a reconciled statement on the service host."""
import argparse
from datetime import datetime
from decimal import Decimal
from contextlib import closing
from service import db

if __name__ == "__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("month")
    parser.add_argument("net_inr")
    args=parser.parse_args()
    month=datetime.strptime(args.month,"%Y-%m").strftime("%Y-%m")
    amount=Decimal(args.net_inr)*100
    if not amount.is_finite() or abs(amount)>10**15 or amount!=int(amount):
        parser.error("Use a rupee amount with at most two decimal places.")
    with closing(db()) as c,c:
        c.execute("insert into settlements values(?,?)",(month,int(amount)))
