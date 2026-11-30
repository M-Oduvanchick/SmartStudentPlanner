"""Scope schedule sources to a study group.

Revision ID: 20261130_0006
Revises: 20261119_0005
Create Date: 2026-11-30
"""

from collections.abc import Sequence

from alembic import op

revision: str = "20261130_0006"
down_revision: str | None = "20261119_0005"
branch_labels: str | Sequence[str] | None = None
depends_on: str | Sequence[str] | None = None


def upgrade() -> None:
    op.create_unique_constraint(
        "uq_schedules_group_id_source_url", "schedules", ["group_id", "source_url"]
    )
    op.drop_constraint("uq_schedules_source_url", "schedules", type_="unique")


def downgrade() -> None:
    op.create_unique_constraint("uq_schedules_source_url", "schedules", ["source_url"])
    op.drop_constraint("uq_schedules_group_id_source_url", "schedules", type_="unique")
